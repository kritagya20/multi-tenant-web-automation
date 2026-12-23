// Compares a run with baseline runs, step by step, ignoring normal run-to-run noise.

import type { RunRecord } from '../record/run-record.ts';

/**
 * Baseline comparison per step p95. Needs >= 3 baseline runs of the same project/env/level (noise first: FRAMEWORK
 * RESEARCH §5.4). A step regresses when candidate > mean + max(3 sd, 10% of mean).
 */
export function compareRuns(candidate: RunRecord, baselines: RunRecord[]): { rows: string[][]; regressions: string[]; note: string } {
  const regressions: string[] = [];
  const rows: string[][] = [];
  const note =
    baselines.length < 3
      ? `only ${baselines.length} baseline run(s): noise cannot be estimated, deltas are informative only (use 5-10 runs)`
      : '';
  for (const [step, s] of Object.entries(candidate.load.steps)) {
    const vals = baselines.map((b) => b.load.steps[step]?.p95).filter((v): v is number => typeof v === 'number');
    if (!vals.length || s.p95 === null) continue;
    const mean = vals.reduce((a, b) => a + b, 0) / vals.length;
    const sd = Math.sqrt(vals.reduce((a, b) => a + (b - mean) ** 2, 0) / Math.max(1, vals.length - 1));
    const limit = mean + Math.max(3 * sd, 0.1 * mean);
    const regressed = baselines.length >= 3 && s.p95 > limit;
    if (regressed)
      regressions.push(
        `${step}: p95 ${Math.round(s.p95)} ms > ${Math.round(limit)} ms (baseline mean ${Math.round(mean)}, sd ${Math.round(sd)})`
      );
    const delta = mean > 0 ? `${(((s.p95 - mean) / mean) * 100).toFixed(1)}%` : '-';
    rows.push([step, String(Math.round(mean)), String(Math.round(sd)), String(Math.round(s.p95)), delta, regressed ? 'REGRESSION' : 'ok']);
  }
  return { rows, regressions, note };
}
