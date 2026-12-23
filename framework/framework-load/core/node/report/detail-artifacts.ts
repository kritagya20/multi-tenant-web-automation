// Generic gzip CSV/NDJSON artifact writers for detailed reports. Projects supply table names, columns and rows.

import fs from 'node:fs';
import path from 'node:path';
import { once } from 'node:events';
import { createGzip } from 'node:zlib';
import type { ReportingConfig } from '../../common/contracts/profile.ts';
import type { ReportTableInput } from '../project/adapter-contract.ts';
import type { DetailedReportingRecord, GenericReportTable } from '../record/run-record.ts';
import {
  fileManifest,
  readTelemetryRows,
  type ArtifactManifest,
  type BusinessEvent,
  type RequestTrace,
} from '../record/telemetry-reader.ts';

const REQUEST_COLUMNS = [
  'timestamp',
  'startedAt',
  'finishedAt',
  'responseTimeMs',
  'wallTimeMs',
  'service',
  'method',
  'route',
  'actualPath',
  'step',
  'flow',
  'scenario',
  'status',
  'expected',
  'expectedStatuses',
  'requestId',
  'correlationId',
  'errorCode',
  'errorMessage',
  'blockedMs',
  'connectingMs',
  'tlsMs',
  'sendingMs',
  'waitingMs',
  'receivingMs',
  'context',
];
const EVENT_COLUMNS = ['timestamp', 'eventType', 'scenario', 'flow', 'iteration', 'vuId', 'fields'];

interface GzipWriter {
  write(line: string): Promise<void>;
  close(): Promise<void>;
}

// Escapes one CSV value, JSON-encoding arrays and objects.
function csvCell(value: unknown): string {
  let raw = value === null || value === undefined ? '' : typeof value === 'object' ? JSON.stringify(value) : String(value);
  if (typeof value === 'string' && /^[=+\-@\t\r]/.test(raw) && !/^[+-]?\d+(\.\d+)?([eE][+-]?\d+)?$/.test(raw)) raw = `'${raw}`;
  return /[",\r\n]/.test(raw) ? `"${raw.replace(/"/g, '""')}"` : raw;
}

// Converts one record to a CSV line in the declared column order.
function csvLine(columns: string[], row: Record<string, unknown>): string {
  return columns.map((column) => csvCell(row[column])).join(',');
}

// Opens an atomic gzip text writer; close renames the completed temp file into place.
function gzipWriter(file: string): GzipWriter {
  const temp = `${file}.tmp`;
  const output = fs.createWriteStream(temp);
  const gzip = createGzip();
  gzip.pipe(output);
  return {
    // Writes one uncompressed text chunk into the gzip stream.
    async write(line) {
      if (!gzip.write(line)) await once(gzip, 'drain');
    },
    // Finalizes gzip output and atomically publishes the completed file.
    async close() {
      gzip.end();
      await once(output, 'close');
      fs.renameSync(temp, file);
    },
  };
}

// Flattens a request row into stable generic CSV columns.
function requestCsv(row: RequestTrace): Record<string, unknown> {
  return {
    ...row,
    expectedStatuses: row.expectedStatuses,
    blockedMs: row.timings.blocked,
    connectingMs: row.timings.connecting,
    tlsMs: row.timings.tls,
    sendingMs: row.timings.sending,
    waitingMs: row.timings.waiting,
    receivingMs: row.timings.receiving,
    context: row.context,
  };
}

// Flattens a business event into stable generic CSV columns.
function eventCsv(row: BusinessEvent): Record<string, unknown> {
  return {
    timestamp: row.timestamp,
    eventType: row.eventType,
    scenario: row.scenario,
    flow: row.flow,
    iteration: row.iteration,
    vuId: row.vuId,
    fields: row.fields,
  };
}

// Writes full request/event CSV exports from the normalized telemetry sidecar in one streaming pass.
export async function writeTelemetryCsv(dir: string, telemetryFile: string): Promise<Record<string, ArtifactManifest>> {
  const requestFile = path.join(dir, 'requests.csv.gz');
  const eventFile = path.join(dir, 'business-events.csv.gz');
  const requests = gzipWriter(requestFile);
  const events = gzipWriter(eventFile);
  await requests.write(`${REQUEST_COLUMNS.join(',')}\n`);
  await events.write(`${EVENT_COLUMNS.join(',')}\n`);
  let requestRows = 0;
  let eventRows = 0;
  for await (const row of readTelemetryRows(telemetryFile)) {
    if (row.kind === 'request') {
      await requests.write(`${csvLine(REQUEST_COLUMNS, requestCsv(row))}\n`);
      requestRows++;
    } else {
      await events.write(`${csvLine(EVENT_COLUMNS, eventCsv(row))}\n`);
      eventRows++;
    }
  }
  await Promise.all([requests.close(), events.close()]);
  return {
    requests: fileManifest(requestFile, requestRows, 'csv+gzip'),
    businessEvents: fileManifest(eventFile, eventRows, 'csv+gzip'),
  };
}

// Writes one project table to gzip CSV and returns its report manifest + bounded browser sample.
async function writeTable(dir: string, key: string, table: ReportTableInput, limit: number): Promise<GenericReportTable> {
  const reserved = new Set([
    'requests',
    'business-events',
    'telemetry',
    'business-records',
    'run',
    'summary',
    'report',
    'junit',
    'reconcile',
  ]);
  if (!/^[a-z][a-z0-9_-]{0,79}$/.test(key) || reserved.has(key)) throw new Error(`invalid or reserved report table key "${key}"`);
  const file = path.join(dir, `${key}.csv.gz`);
  const writer = gzipWriter(file);
  await writer.write(`${table.columns.map(csvCell).join(',')}\n`);
  for (const row of table.rows) await writer.write(`${csvLine(table.columns, row)}\n`);
  await writer.close();
  return {
    title: table.title,
    description: table.description,
    columns: table.columns,
    rowCount: table.rows.length,
    sampleRows: table.rows.slice(0, limit),
    sampleTruncated: table.rows.length > limit,
    artifact: fileManifest(file, table.rows.length, 'csv+gzip'),
  };
}

// Writes the project-owned report tables to full CSV exports plus one canonical table-tagged NDJSON gzip sidecar.
export async function writeBusinessTables(
  dir: string,
  tables: Record<string, ReportTableInput>,
  config: ReportingConfig
): Promise<DetailedReportingRecord> {
  const canonicalFile = path.join(dir, 'business-records.ndjson.gz');
  const canonical = gzipWriter(canonicalFile);
  let totalRows = 0;
  const out: Record<string, GenericReportTable> = {};
  for (const [key, table] of Object.entries(tables)) {
    const limit = Number(table.large ? (config.largeTableMaxRows ?? 50000) : (config.businessTableMaxRows ?? 20000));
    out[key] = await writeTable(dir, key, table, limit);
    for (const row of table.rows) {
      await canonical.write(`${JSON.stringify({ table: key, row })}\n`);
      totalRows++;
    }
  }
  await canonical.close();
  return {
    status: 'PASS',
    tables: out,
    artifact: fileManifest(canonicalFile, totalRows, 'ndjson+gzip'),
  };
}

// Validates a manifest against a local artifact; returns a problem string or null.
export function validateArtifact(dir: string, artifact: ArtifactManifest | undefined): string | null {
  if (!artifact) return null;
  if (artifact.file !== path.basename(artifact.file) || !/^[a-zA-Z0-9._-]+$/.test(artifact.file))
    return `unsafe artifact path "${artifact.file}"`;
  const root = `${path.resolve(dir)}${path.sep}`;
  const file = path.resolve(dir, artifact.file);
  if (!file.startsWith(root)) return `artifact path escapes report folder: ${artifact.file}`;
  if (!fs.existsSync(file)) return `${artifact.file} is missing`;
  const actual = fileManifest(file, artifact.rows, artifact.format);
  if (actual.bytes !== artifact.bytes) return `${artifact.file} size is ${actual.bytes}, expected ${artifact.bytes}`;
  if (actual.sha256 !== artifact.sha256) return `${artifact.file} SHA-256 does not match run.json`;
  return null;
}
