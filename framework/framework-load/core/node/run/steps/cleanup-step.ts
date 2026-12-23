// Run step 2: let the project clean leftovers of earlier runs before anything is measured (the project decides what and where).

import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Runs the adapter's pre-run cleanup when it has one; returns false when the cleanup failed and the run must stop.
export async function cleanupStep(s: RunSession): Promise<boolean> {
  const { ctx } = s;
  if (!ctx.adapter.preRun) {
    s.rec.cleanup = { ok: true, skipped: 'the project defines no pre-run cleanup', messages: [], counts: {} };
    return true;
  }
  printStep('Pre-run cleanup');
  try {
    s.rec.cleanup = await ctx.adapter.preRun(ctx, { runId: s.runId, dir: s.dir });
  } catch (e) {
    s.rec.cleanup = { ok: false, messages: [`pre-run cleanup threw: ${(e as Error).message}`], counts: {} };
  }
  for (const m of s.rec.cleanup.messages) console.log(`  ${m}`);
  return s.rec.cleanup.ok;
}
