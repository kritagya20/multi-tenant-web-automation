// Streams k6 gzip JSON points into a compact generic telemetry sidecar plus bounded report indexes. No project vocabulary.

import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import readline from 'node:readline';
import { once } from 'node:events';
import { createGunzip, createGzip } from 'node:zlib';
import { assertTelemetryKey, redactTelemetryText } from '../../common/safety/telemetry-privacy.ts';

export interface RequestTrace {
  kind: 'request';
  timestamp: string;
  startedAt: string;
  finishedAt: string;
  responseTimeMs: number;
  wallTimeMs: number;
  service: string;
  method: string;
  route: string;
  actualPath: string;
  step: string;
  flow: string;
  scenario: string;
  status: number;
  expected: boolean;
  expectedStatuses: number[];
  requestId: string;
  correlationId: string;
  errorCode: number;
  errorMessage: string;
  timings: { blocked: number; connecting: number; tls: number; sending: number; waiting: number; receiving: number };
  context: Record<string, string | number | boolean>;
}

export interface BusinessEvent {
  kind: 'event';
  timestamp: string;
  eventType: string;
  scenario: string;
  flow: string;
  iteration: number;
  vuId: number;
  fields: Record<string, string | number | boolean | unknown[]>;
}

export interface ArtifactManifest {
  file: string;
  bytes: number;
  sha256: string;
  rows: number;
  format: string;
}

export interface EndpointTelemetry {
  service: string;
  method: string;
  route: string;
  step: string;
  count: number;
  unexpected: number;
  p50: number | null;
  p95: number | null;
  p99: number | null;
  max: number | null;
  statuses: Record<string, number>;
}

export interface TimelineBucket {
  at: string;
  seconds: number;
  requests: number;
  unexpected: number;
  p50: number | null;
  p95: number | null;
  events: number;
}

export interface TelemetryParseResult {
  ok: boolean;
  requestCount: number;
  businessEventCount: number;
  malformedLines: number;
  invalidRows: number;
  ignoredPoints: number;
  requestSamples: RequestTrace[];
  businessEventSamples: BusinessEvent[];
  requestSamplesTruncated: boolean;
  businessEventSamplesTruncated: boolean;
  endpoints: EndpointTelemetry[];
  timeline: TimelineBucket[];
  artifact: ArtifactManifest;
}

interface ParseOptions {
  requestSampleLimit: number;
  businessSampleLimit: number;
  timelineMaxBuckets: number;
  slowByStep?: Record<string, number>;
}

interface Point {
  metric?: string;
  type?: string;
  data?: { time?: string; value?: number; metadata?: Record<string, string>; tags?: Record<string, string> };
}

interface Histogram {
  count: number;
  max: number;
  buckets: number[];
}

const HISTOGRAM_BOUNDS = Array.from({ length: 96 }, (_unused, index) => 0.1 * 1.25 ** index);

// Creates a fixed-memory latency histogram.
function newHistogram(): Histogram {
  return { count: 0, max: 0, buckets: Array(HISTOGRAM_BOUNDS.length + 1).fill(0) };
}

// Adds one latency to a fixed-memory histogram.
function addHistogram(histogram: Histogram, value: number): void {
  histogram.count++;
  histogram.max = Math.max(histogram.max, value);
  let index = HISTOGRAM_BOUNDS.findIndex((bound) => value <= bound);
  if (index < 0) index = HISTOGRAM_BOUNDS.length;
  histogram.buckets[index]++;
}

// Merges a histogram without expanding its observations.
function mergeHistogram(target: Histogram, source: Histogram): void {
  target.count += source.count;
  target.max = Math.max(target.max, source.max);
  for (let index = 0; index < target.buckets.length; index++) target.buckets[index] += source.buckets[index] || 0;
}

// Estimates a percentile from the fixed histogram (bounded memory, unlike retaining every duration).
function histogramPercentile(histogram: Histogram, p: number): number | null {
  if (!histogram.count) return null;
  const target = Math.ceil((p / 100) * histogram.count);
  let cumulative = 0;
  for (let index = 0; index < histogram.buckets.length; index++) {
    cumulative += histogram.buckets[index] || 0;
    if (cumulative >= target) return index < HISTOGRAM_BOUNDS.length ? (HISTOGRAM_BOUNDS[index] as number) : histogram.max;
  }
  return histogram.max;
}

const REQUEST_KEYS = new Set([
  'request_id',
  'correlation_id',
  'flow',
  'step',
  'service',
  'method',
  'route',
  'actual_path',
  'status',
  'expected',
  'expected_statuses',
  'started_at_ms',
  'finished_at_ms',
  'wall_time_ms',

  'response_time_ms',
  'blocked_ms',
  'connecting_ms',
  'tls_ms',
  'sending_ms',
  'waiting_ms',
  'receiving_ms',
  'error_code',
  'error_message',
  'scenario',
  'vu_id',
  'iteration',
]);
const EVENT_KEYS = new Set(['event_type', 'scenario', 'flow', 'vu_id', 'iteration']);

// Converts a metadata value to a finite number, or zero when absent/invalid.
function numberOf(value: unknown): number {
  const n = Number(value);
  return Number.isFinite(n) ? n : 0;
}

// Converts a metadata value to a boolean without treating the string "false" as true.
function booleanOf(value: unknown): boolean {
  return value === true || value === 'true' || value === 1 || value === '1';
}

// Parses a JSON-encoded list of expected statuses.
function expectedStatuses(value: unknown): number[] {
  try {
    const x = JSON.parse(String(value || '[]'));
    return Array.isArray(x) ? x.map(Number).filter(Number.isFinite) : [];
  } catch {
    return [];
  }
}

// Converts epoch milliseconds to ISO, falling back to the point timestamp.
function isoOf(ms: unknown, fallback: string): string {
  const n = numberOf(ms);
  return n > 0 ? new Date(n).toISOString() : fallback;
}

// Rejects metadata field names that could leak credentials, bodies or customer identity.
function assertSafeMetadata(metadata: Record<string, string>): void {
  for (const key of Object.keys(metadata)) assertTelemetryKey(key);
}

// Returns non-standard request metadata as project-neutral context dimensions.
function requestContext(metadata: Record<string, string>): RequestTrace['context'] {
  return Object.fromEntries(
    Object.entries(metadata)
      .filter(([key]) => !REQUEST_KEYS.has(key))
      .map(([key, value]) => [key, value === 'true' ? true : value === 'false' ? false : redactTelemetryText(key, value)])
  );
}

// Normalizes one perf_request_trace point.
function requestFrom(point: Point): RequestTrace | null {
  const data = point.data || {};
  const m = data.metadata || {};
  assertSafeMetadata(m);
  if (!data.time || !m.request_id || !m.step || !m.method || !m.route) return null;
  return {
    kind: 'request',
    timestamp: data.time,
    startedAt: isoOf(m.started_at_ms, data.time),
    finishedAt: isoOf(m.finished_at_ms, data.time),
    responseTimeMs: numberOf(data.value ?? m.response_time_ms),
    wallTimeMs: numberOf(m.wall_time_ms),
    service: m.service || '',
    method: m.method,
    route: m.route,
    actualPath: redactTelemetryText('actual_path', m.actual_path || m.route),
    step: m.step,
    flow: m.flow || '',
    scenario: m.scenario || data.tags?.scenario || '',
    status: numberOf(m.status),
    expected: booleanOf(m.expected),
    expectedStatuses: expectedStatuses(m.expected_statuses),
    requestId: m.request_id,
    correlationId: m.correlation_id || '-',
    errorCode: numberOf(m.error_code),
    errorMessage: redactTelemetryText('error_message', m.error_message || ''),
    timings: {
      blocked: numberOf(m.blocked_ms),
      connecting: numberOf(m.connecting_ms),
      tls: numberOf(m.tls_ms),
      sending: numberOf(m.sending_ms),
      waiting: numberOf(m.waiting_ms),
      receiving: numberOf(m.receiving_ms),
    },
    context: requestContext(m),
  };
}

// Decodes JSON arrays while leaving scalar project fields typed when possible.
function eventValue(key: string, value: string): string | boolean | unknown[] {
  if (value.startsWith('[')) {
    try {
      const parsed = JSON.parse(value);
      if (Array.isArray(parsed)) return parsed;
    } catch {
      // Preserve malformed project data as text; consistency checks will expose it.
    }
  }
  if (value === 'true' || value === 'false') return value === 'true';
  return redactTelemetryText(key, value);
}

// Normalizes one perf_business_event point while preserving only safe project-owned fields.
function eventFrom(point: Point): BusinessEvent | null {
  const data = point.data || {};
  const m = data.metadata || {};
  assertSafeMetadata(m);
  if (!data.time || !m.event_type) return null;
  return {
    kind: 'event',
    timestamp: data.time,
    eventType: m.event_type,
    scenario: m.scenario || data.tags?.scenario || '',
    flow: m.flow || '',
    iteration: numberOf(m.iteration),
    vuId: numberOf(m.vu_id),
    fields: Object.fromEntries(
      Object.entries(m)
        .filter(([key]) => !EVENT_KEYS.has(key))
        .map(([key, value]) => [key, eventValue(key, value)])
    ),
  };
}

// Computes a SHA-256 and byte count for a completed artifact.
export function fileManifest(file: string, rows: number, format: string): ArtifactManifest {
  const hash = crypto.createHash('sha256');
  const handle = fs.openSync(file, 'r');
  const buffer = Buffer.allocUnsafe(64 * 1024);
  try {
    let read = 0;
    do {
      read = fs.readSync(handle, buffer, 0, buffer.length, null);
      if (read) hash.update(buffer.subarray(0, read));
    } while (read);
  } finally {
    fs.closeSync(handle);
  }
  return { file: path.basename(file), bytes: fs.statSync(file).size, sha256: hash.digest('hex'), rows, format };
}

// Aggregates raw second buckets into at most maxBuckets timeline rows.
function timelineOf(
  raw: Map<number, { requests: number; unexpected: number; histogram: Histogram; events: number }>,
  maxBuckets: number
): TimelineBucket[] {
  if (!raw.size) return [];
  const seconds = [...raw.keys()].sort((a, b) => a - b);
  const width = Math.max(1, Math.ceil(((seconds.at(-1) as number) - (seconds[0] as number) + 1) / Math.max(1, maxBuckets)));
  const grouped = new Map<number, { requests: number; unexpected: number; histogram: Histogram; events: number }>();
  for (const [second, value] of raw) {
    const at = Math.floor(second / width) * width;
    const row = grouped.get(at) || { requests: 0, unexpected: 0, histogram: newHistogram(), events: 0 };
    row.requests += value.requests;
    row.unexpected += value.unexpected;
    row.events += value.events;
    mergeHistogram(row.histogram, value.histogram);
    grouped.set(at, row);
  }
  return [...grouped.entries()]
    .sort(([a], [b]) => a - b)
    .map(([at, row]) => ({
      at: new Date(at * 1000).toISOString(),
      seconds: width,
      requests: row.requests,
      unexpected: row.unexpected,
      p50: histogramPercentile(row.histogram, 50),
      p95: histogramPercentile(row.histogram, 95),
      events: row.events,
    }));
}

// Writes a gzip chunk with backpressure so a fast reader cannot grow memory without bound.
async function writeGzip(gzip: ReturnType<typeof createGzip>, line: string): Promise<void> {
  if (!gzip.write(line)) await once(gzip, 'drain');
}

// Streams a k6 .json.gz output to normalized telemetry.ndjson.gz and returns bounded report indexes.
export async function parseTelemetry(rawFile: string, outputFile: string, options: ParseOptions): Promise<TelemetryParseResult> {
  // k6 stopped before its first sample (init error, bad profile, missing exports): a rejected promise the load step records,
  // not a stream 'error' event that crashes the CLI before run.json is final
  if (!fs.existsSync(rawFile))
    throw new Error(`k6 wrote no telemetry file (${path.basename(rawFile)}): it stopped before sending, see k6.log`);
  const source = fs.createReadStream(rawFile);
  const input = source.pipe(createGunzip());
  // a read error later in the file ends the line loop with that error (pipe() does not forward it)
  source.on('error', (e) => input.destroy(e));
  const temp = `${outputFile}.tmp`;
  fs.mkdirSync(path.dirname(outputFile), { recursive: true });
  const gzip = createGzip();
  const output = fs.createWriteStream(temp);
  gzip.pipe(output);
  const lines = readline.createInterface({ input, crlfDelay: Infinity });
  let requestCount = 0;
  let businessEventCount = 0;
  let malformedLines = 0;
  let invalidRows = 0;
  let ignoredPoints = 0;
  const normal: RequestTrace[] = [];
  const priority: RequestTrace[] = [];
  const events: BusinessEvent[] = [];
  const endpointState = new Map<
    string,
    {
      service: string;
      method: string;
      route: string;
      step: string;
      count: number;
      unexpected: number;
      histogram: Histogram;
      statuses: Record<string, number>;
    }
  >();
  const seconds = new Map<number, { requests: number; unexpected: number; histogram: Histogram; events: number }>();
  try {
    for await (const line of lines) {
      if (!line.trim()) continue;
      let point: Point;
      try {
        point = JSON.parse(line) as Point;
      } catch {
        malformedLines++;
        continue;
      }
      if (point.type !== 'Point') continue;
      if (point.metric === 'perf_request_trace') {
        let row: RequestTrace | null;
        try {
          row = requestFrom(point);
        } catch {
          invalidRows++;
          continue;
        }
        if (!row) {
          invalidRows++;
          continue;
        }
        requestCount++;
        await writeGzip(gzip, `${JSON.stringify(row)}\n`);
        const limit = Math.max(0, options.requestSampleLimit);
        const isSlow = row.responseTimeMs > Number(options.slowByStep?.[row.step] ?? Number.POSITIVE_INFINITY);
        if ((!row.expected || isSlow) && priority.length < limit) priority.push(row);
        else if (normal.length < limit) normal.push(row);
        const key = `${row.service}\0${row.method}\0${row.route}\0${row.step}`;
        const ep = endpointState.get(key) || {
          service: row.service,
          method: row.method,
          route: row.route,
          step: row.step,
          count: 0,
          unexpected: 0,
          histogram: newHistogram(),
          statuses: {},
        };
        ep.count++;
        if (!row.expected) ep.unexpected++;
        addHistogram(ep.histogram, row.responseTimeMs);
        ep.statuses[String(row.status)] = (ep.statuses[String(row.status)] || 0) + 1;
        endpointState.set(key, ep);
        const second = Math.floor(new Date(row.finishedAt).getTime() / 1000);
        const b = seconds.get(second) || { requests: 0, unexpected: 0, histogram: newHistogram(), events: 0 };
        b.requests++;
        if (!row.expected) b.unexpected++;
        addHistogram(b.histogram, row.responseTimeMs);
        seconds.set(second, b);
      } else if (point.metric === 'perf_business_event') {
        let row: BusinessEvent | null;
        try {
          row = eventFrom(point);
        } catch {
          invalidRows++;
          continue;
        }
        if (!row) {
          invalidRows++;
          continue;
        }
        businessEventCount++;
        await writeGzip(gzip, `${JSON.stringify(row)}\n`);
        if (events.length < Math.max(0, options.businessSampleLimit)) events.push(row);
        const second = Math.floor(new Date(row.timestamp).getTime() / 1000);
        const b = seconds.get(second) || { requests: 0, unexpected: 0, histogram: newHistogram(), events: 0 };
        b.events++;
        seconds.set(second, b);
      } else {
        ignoredPoints++;
      }
    }
    gzip.end();
    await once(output, 'close');
    fs.renameSync(temp, outputFile);
  } catch (error) {
    gzip.destroy();
    output.destroy();
    fs.rmSync(temp, { force: true });
    throw error;
  }
  const requestSamples = [...priority, ...normal].slice(0, options.requestSampleLimit);
  return {
    ok: malformedLines === 0 && invalidRows === 0,
    requestCount,
    businessEventCount,
    malformedLines,
    invalidRows,
    ignoredPoints,
    requestSamples,
    businessEventSamples: events,
    requestSamplesTruncated: requestCount > requestSamples.length,
    businessEventSamplesTruncated: businessEventCount > events.length,
    endpoints: [...endpointState.values()]
      .map((ep) => ({
        service: ep.service,
        method: ep.method,
        route: ep.route,
        step: ep.step,
        count: ep.count,
        unexpected: ep.unexpected,
        p50: histogramPercentile(ep.histogram, 50),
        p95: histogramPercentile(ep.histogram, 95),
        p99: histogramPercentile(ep.histogram, 99),
        max: ep.histogram.count ? ep.histogram.max : null,
        statuses: ep.statuses,
      }))
      .sort((a, b) => b.count - a.count),
    timeline: timelineOf(seconds, options.timelineMaxBuckets),
    artifact: fileManifest(outputFile, requestCount + businessEventCount, 'ndjson+gzip'),
  };
}

// Iterates normalized telemetry rows from the canonical gzip sidecar without loading the full file.
export async function* readTelemetryRows(file: string): AsyncGenerator<RequestTrace | BusinessEvent> {
  const input = fs.createReadStream(file).pipe(createGunzip());
  const lines = readline.createInterface({ input, crlfDelay: Infinity });
  for await (const line of lines) {
    if (!line.trim()) continue;
    const row = JSON.parse(line) as RequestTrace | BusinessEvent;
    if (row.kind === 'request' || row.kind === 'event') yield row;
  }
}
