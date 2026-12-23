// perf plan: shows what a level would do and how many consumable units it needs. Sends nothing, reads no DB.

import { unitsPerPartition } from '../../../common/planning/build-budget.ts';
import type { Ctx } from '../../project/adapter-contract.ts';

// Prints a level's scenarios and per-partition consumable budget.
export function printPlan(ctx: Ctx): void {
  const p = ctx.plan;
  console.log(`\nLevel ${ctx.levelName}: ${p.level.description || ''}`);
  console.log(
    `  partitions=${p.budget.partitions} mode=${p.level.mode}${ctx.partitionIds.length ? ` ids=${ctx.partitionIds.join(',')}` : ''}`
  );
  for (const [name, sc] of Object.entries(p.scenarios)) {
    const shape =
      sc.executor === 'ramping-arrival-rate'
        ? `peak ${Math.max(...(sc.stages as { target: number }[]).map((s) => s.target))}/h, VUs ${sc.preAllocatedVUs}..${sc.maxVUs}`
        : `${sc.vus} VU x ${sc.iterations} iteration(s), start ${sc.startTime}`;
    const it = p.iterations[sc.exec] !== undefined ? `, ~${Math.round(p.iterations[sc.exec] as number)} iterations` : '';
    console.log(`  scenario ${name.padEnd(28)} ${sc.executor.padEnd(22)} ${shape}${it}`);
  }
  for (const [kind, k] of Object.entries(p.budget.kinds)) {
    const perPartition = unitsPerPartition(p.budget, kind);
    console.log(
      `  ${kind} budget: ${perPartition} per partition (margin x${p.budget.margin}), ${perPartition * p.budget.partitions} total`
    );
    for (const [flow, sl] of Object.entries(k.slices))
      console.log(`    ${flow.padEnd(24)} offset ${sl.offset}, ${sl.need} units (${sl.unitsPerIteration}/iteration)`);
  }
  for (const w of p.warnings) console.log(`  WARNING: ${w}`);
}

// The plan command: prints the plan and exits 0.
export function planCommand(ctx: Ctx): number {
  printPlan(ctx);
  return 0;
}
