// The state of one run (its id, folder, growing run record and time window) and the two operations on it:
// checkpoint after each step, and finish with the verdict and all report files.

import fs from 'node:fs';
import path from 'node:path';
import type { Ctx } from '../project/adapter-contract.ts';
import { buildMeta } from '../record/run-metadata.ts';
import type { RunRecord } from '../record/run-record.ts';
import { finalizeVerdict } from '../record/verdict-writer.ts';
import { historyLine } from '../report/history-line.ts';
import { writeArtifacts } from '../report/write-artifacts.ts';
import { ROOT } from '../infra/repo-root.ts';
import { str } from '../infra/command-line-args.ts';
import { loadReportsRoot, newRunId, reportDirFor } from './run-id.ts';
import { writeLoadRunIndex } from '../report/java-report-link.ts';

export interface RunSession {
  ctx: Ctx;
  runId: string;
  dir: string;
  rec: Omit<RunRecord, 'verdict'>;
  window: { start: string; end: string | null };
  reconcileRequired: boolean;
  reached: string;
}

// A record with nothing measured yet (everything "not run").
function emptyRecord(ctx: Ctx): Omit<RunRecord, 'verdict'> {
  return {
    schemaVersion: 2,
    meta: {},
    plan: {
      scenarios: ctx.plan.scenarios,
      iterations: ctx.plan.iterations,
      budget: ctx.plan.budget,
      warnings: ctx.plan.warnings,
      skipped: ctx.plan.skipped || [],
    },
    gates: [],
    preflight: { ok: false, summary: [] },
    data: { ok: true, seededUnits: 0, messages: [] },
    load: {
      ran: false,
      k6ExitCode: null,
      steps: {},
      flows: {},
      counters: {},
      rates: {},
      trends: {},
      failedThresholds: [],
      droppedIterations: 0,
      httpRequests: 0,
    },
    generator: { samples: [], cpuP90: null, cpuMax: null },
    correctness: { status: 'NOT_RUN', results: [] },
    failures: [],
    telemetry: {
      status: 'NOT_RUN',
      expectedRequestCount: 0,
      expectedBusinessEventCount: 0,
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
    },
    reporting: { status: 'NOT_RUN', tables: {} },
  };
}

// Creates the run id, the report folder and an empty record.
export function newRunSession(ctx: Ctx): RunSession {
  const runId = str(ctx.args['run-id']) || newRunId(ctx);
  const dir = reportDirFor(ctx, runId);
  fs.mkdirSync(dir, { recursive: true });
  return {
    ctx,
    runId,
    dir,
    rec: emptyRecord(ctx),
    window: { start: '', end: null },
    reconcileRequired: !ctx.args['no-reconcile'],
    reached: 'start',
  };
}

// Prints a section heading for the run.
export function printStep(title: string): void {
  console.log(`\n=== ${title}`);
}

// Saves run.json after a step so a killed run still shows how far it got (INVALID until complete).
export function checkpoint(s: RunSession, name: string): void {
  s.reached = name;
  finishRun(s, false);
}

// Computes the verdict and writes all report files; a complete run also appends the history line and prints the result.
export function finishRun(s: RunSession, complete = true): RunRecord {
  s.rec.meta = { ...buildMeta(s.ctx, s.runId, s.window), complete, reachedStep: s.reached };
  const full = finalizeVerdict(s.ctx, s.rec, s.reconcileRequired);
  if (!complete) {
    full.verdict = {
      verdict: 'INVALID',
      reasons: [`run did not complete (last step reached: ${s.reached})`, ...full.verdict.reasons],
      exitCode: 3,
    };
    writeArtifacts(s.dir, full);
    return full;
  }
  writeArtifacts(s.dir, full);
  const historyFile = path.join(loadReportsRoot(s.ctx.adapter), 'history.ndjson');
  fs.mkdirSync(path.dirname(historyFile), { recursive: true });
  fs.appendFileSync(historyFile, `${JSON.stringify(historyLine(full))}\n`);
  printStep(`Verdict: ${full.verdict.verdict}`);
  for (const r of full.verdict.reasons) console.log(`  - ${r}`);
  console.log(`  report: ${path.relative(ROOT, path.join(s.dir, 'report.html'))}`);
  console.log(`  all load runs of the app: ${path.relative(ROOT, writeLoadRunIndex(s.ctx.adapter))}`);
  return full;
}
