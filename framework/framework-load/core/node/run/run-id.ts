// Run identifiers and the report folder of a run.

import path from 'node:path';
import { appModule } from '../infra/java-exports-files.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { Ctx, NodeAdapter } from '../project/adapter-contract.ts';

// Makes a run id that reads and sorts in time order: 2026-11-17_17-17-54_stage_SOAK_1 (local time, then env, then level).
export function newRunId(ctx: Ctx): string {
  return runIdFor(ctx.envName, ctx.levelName, new Date());
}

// Builds the run id for an env, a level and a moment (also used by suites to name each child run in advance).
export function runIdFor(envName: string, levelName: string, d: Date): string {
  // Left-pads a number to two digits.
  const p = (n: number) => String(n).padStart(2, '0');
  const day = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
  const time = `${p(d.getHours())}-${p(d.getMinutes())}-${p(d.getSeconds())}`;
  return `${day}_${time}_${envName}_${levelName}`;
}

/**
 * Folder of every load report of the app, in the app module's Java report tree: <app module>/ExtentReports/<tenant>-<app>/load
 * (run folders, history.ndjson, suites/, index.html), next to the UI and API report folders of the same app.
 */
export function loadReportsRoot(adapter: NodeAdapter): string {
  const binding = adapter.definition.javaExports;
  return path.resolve(ROOT, appModule(binding), 'ExtentReports', `${binding.tenant}-${binding.app}`, 'load');
}

// Folder where one run's report files are stored.
export function reportDirFor(ctx: Ctx, runId: string): string {
  return path.join(loadReportsRoot(ctx.adapter), runId);
}
