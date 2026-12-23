// perf gates: runs every pre-run gate and prints the result.

import { printGates } from '../../gates/print-gates.ts';
import { runGates } from '../../gates/run-gates.ts';
import type { Ctx } from '../../project/adapter-contract.ts';

// Runs all gates for the chosen env and level; exit 0 when none failed.
export function gatesCommand(ctx: Ctx): number {
  const results = runGates(ctx.adapter, {
    envName: ctx.envName,
    profileName: ctx.profileName,
    levelName: ctx.levelName,
  });
  return printGates(results) ? 0 : 1;
}
