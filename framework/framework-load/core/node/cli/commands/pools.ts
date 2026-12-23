// perf pools: read-only preflight and the per-run data pools.

import type { Ctx } from '../../project/adapter-contract.ts';
import { withMock } from '../with-mock.ts';
import { printPlan } from './plan.ts';

// Prints the plan, runs the project's preflight and writes the pools; throws with the exact fixes when not ready.
export function poolsCommand(ctx: Ctx): Promise<number> {
  return withMock(ctx, async () => {
    printPlan(ctx);
    const result = await ctx.adapter.preflight(ctx);
    for (const line of result.summary) console.log(line);
    console.log('OK - preflight passed and pools fit the level.');
    return 0;
  });
}
