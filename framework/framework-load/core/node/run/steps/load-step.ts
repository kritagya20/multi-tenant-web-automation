// Run step 4: starts k6 and reads what it measured (summary, failure samples, load-generator CPU) into the record.

import path from 'node:path';
import { failureBlocksFromLog, failuresFromLog } from '../../record/failure-log-reader.ts';
import { fileManifest, parseTelemetry } from '../../record/telemetry-reader.ts';
import { writeTelemetryCsv } from '../../report/detail-artifacts.ts';
import fs from 'node:fs';
import { loadFromSummary, percentile } from '../../record/summary-reader.ts';
import { runK6 } from '../k6-process.ts';
import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Environment variables the project's k6 entry reads.
function k6Environment(s: RunSession): Record<string, string> {
  const { ctx } = s;
  return {
    TARGET_ENV: ctx.envName,
    PROFILE: ctx.profileName,
    LEVEL: ctx.levelName,
    RUN_ID: s.runId,
    REPORT_DIR: s.dir,
    PARTITION_IDS: ctx.partitionIds.join(','),
    SKIP_FLOWS: ctx.skipFlows.join(','),
    CONFIRM: ctx.args.confirm ? 'YES' : '',
    // steps: every call and check is logged (smoke levels); quiet: warnings, failures and progress (load levels). A LOG_MODE set in the shell wins.
    LOG_MODE: process.env.LOG_MODE || (ctx.plan.level.mode === 'load' ? 'quiet' : 'steps'),
    K6_WEB_DASHBOARD: 'true',
    K6_WEB_DASHBOARD_EXPORT: path.join(s.dir, 'k6-dashboard.html'),
    K6_WEB_DASHBOARD_PORT: ctx.args.dashboard ? '5665' : '-1',
  };
}

// Prints the first failed iterations with the step where each one drifted (the same text is in k6.log), so the console ends with the answer.
function printFailureBlocks(blocks: string[]): void {
  if (!blocks.length) return;
  printStep('Where it drifted (first failed iterations)');
  for (const block of blocks) console.log(block);
}

// Runs k6 for the plan and fills the load, generator and failure sections of the record.
export async function loadStep(s: RunSession): Promise<void> {
  const { ctx, dir } = s;
  printStep(`k6 run ${s.runId}`);
  s.window.start = new Date(Date.now() - 5000).toISOString();
  const rawTelemetry = path.join(dir, 'k6-points.json.gz');
  const normalizedTelemetry = path.join(dir, 'telemetry.ndjson.gz');
  // --quiet: no progress bar (it floods non-terminal output and k6.log); granular output is gzip-compressed in-process.
  const k6 = await runK6(ctx, ctx.adapter.definition.paths.k6Entry, k6Environment(s), path.join(dir, 'k6.log'), [
    '--quiet',
    '--out',
    `json=${rawTelemetry}`,
  ]);
  s.window.end = new Date(Date.now() + 5000).toISOString();
  s.rec.load = {
    ...loadFromSummary(path.join(dir, 'summary.json'), ctx.adapter.definition.summaryCounters, ctx.adapter.definition.summaryTrends || []),
    k6ExitCode: k6.exitCode,
  };
  s.rec.load.ran = s.rec.load.ran || k6.exitCode === 0 || k6.exitCode === 99;
  const cpus = k6.samples.map((x) => x.cpu);
  s.rec.generator = {
    samples: k6.samples,
    cpuP90: percentile(cpus, 90),
    cpuMax: cpus.length ? cpus.reduce((max, value) => Math.max(max, value), 0) : null,
  };
  s.rec.failures = failuresFromLog(path.join(dir, 'k6.log'));
  printFailureBlocks(failureBlocksFromLog(path.join(dir, 'k6.log')));

  const reporting = ctx.profile.reporting || {};
  try {
    const parsed = await parseTelemetry(rawTelemetry, normalizedTelemetry, {
      requestSampleLimit: Number(reporting.requestTableMaxRows ?? 10000),
      businessSampleLimit: Number(reporting.businessTableMaxRows ?? 20000),
      timelineMaxBuckets: Number(reporting.timelineMaxBuckets ?? 1200),
      slowByStep: ctx.profile.thresholds.stepP95Ms,
    });
    const expectedRequestCount = s.rec.load.httpRequests || 0;
    const expectedBusinessEvents = s.rec.load.counters.perf_business_event || 0;
    const complete = parsed.ok && parsed.requestCount === expectedRequestCount && parsed.businessEventCount === expectedBusinessEvents;
    for (const endpoint of parsed.endpoints) {
      if (!s.rec.load.steps[endpoint.step]) {
        s.rec.load.steps[endpoint.step] = {
          count: endpoint.count,
          p50: endpoint.p50,
          p95: endpoint.p95,
          p99: endpoint.p99,
          max: endpoint.max,
          thresholdOk: null,
        };
      }
    }
    s.rec.telemetry = {
      status: complete ? 'PASS' : 'INCOMPLETE',
      expectedRequestCount,
      expectedBusinessEventCount: expectedBusinessEvents,
      requestCount: parsed.requestCount,
      businessEventCount: parsed.businessEventCount,
      malformedLines: parsed.malformedLines,
      invalidRows: parsed.invalidRows,
      requestSamples: parsed.requestSamples,
      businessEventSamples: parsed.businessEventSamples,
      requestSamplesTruncated: parsed.requestSamplesTruncated,
      businessEventSamplesTruncated: parsed.businessEventSamplesTruncated,
      endpoints: parsed.endpoints,
      timeline: parsed.timeline,
      artifact: parsed.artifact,
      exports: await writeTelemetryCsv(dir, normalizedTelemetry),
    };
    if (reporting.retainRawK6OutputOnSuccess === true) s.rec.telemetry.rawArtifact = fileManifest(rawTelemetry, 0, 'k6-json+gzip');
    else fs.rmSync(rawTelemetry, { force: true });
  } catch (error) {
    s.rec.telemetry = {
      status: 'ERROR',
      error: (error as Error).message,
      expectedRequestCount: s.rec.load.httpRequests || 0,
      expectedBusinessEventCount: s.rec.load.counters.perf_business_event || 0,
      requestCount: 0,
      businessEventCount: 0,
      malformedLines: 0,
      invalidRows: 0,
      requestSamples: [],
      businessEventSamples: [],
      requestSamplesTruncated: false,
      businessEventSamplesTruncated: false,
      endpoints: [],
      timeline: [],
      rawArtifact: fs.existsSync(rawTelemetry) ? fileManifest(rawTelemetry, 0, 'k6-json+gzip') : undefined,
    };
  }
}
