// perf compare --run <id> --baseline <id,id,...>: p95 per step against baseline runs; exit 1 on a regression beyond noise.

import type { Ctx } from '../../project/adapter-contract.ts';
import { compareRuns } from '../../report/baseline-compare.ts';
import { loadRecord } from '../load-record.ts';

// Prints one row per step (baseline mean, spread, this run, change) and returns 1 when a step regressed.
export function compareCommand(ctx: Ctx): number {
  const candidate = loadRecord(ctx, String(ctx.args.run)).rec;
  const baselineIds = String(ctx.args.baseline || '')
    .split(',')
    .filter(Boolean);
  const comparison = compareRuns(
    candidate,
    baselineIds.map((id) => loadRecord(ctx, id).rec)
  );
  if (comparison.note) console.log(`NOTE: ${comparison.note}`);
  console.log(`${'step'.padEnd(30)} ${'mean'.padStart(7)} ${'sd'.padStart(6)} ${'run'.padStart(7)} ${'delta'.padStart(8)}`);
  for (const [step, mean, sd, run, delta, verdict] of comparison.rows) {
    console.log(
      `${(step as string).padEnd(30)} ${(mean as string).padStart(7)} ${(sd as string).padStart(6)} ${(run as string).padStart(7)} ${(delta as string).padStart(8)}  ${verdict}`
    );
  }
  return comparison.regressions.length ? 1 : 0;
}
