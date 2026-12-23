// perf run: the whole run (gates, data refill, preflight, k6, reconcile, reports).

import type { Ctx } from '../../project/adapter-contract.ts';
import { runAll } from '../../run/run-all.ts';
import { withMock } from '../with-mock.ts';

// Runs the full pipeline; the exit code is the verdict's (0 PASS, 1 FAIL, 3 INVALID).
export function runCommand(ctx: Ctx): Promise<number> {
  return withMock(ctx, async () => (await runAll(ctx)).verdict.exitCode);
}
