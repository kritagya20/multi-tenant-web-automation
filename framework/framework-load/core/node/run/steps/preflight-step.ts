// Run step 3: read-only preflight and the per-run data pools. Nothing is sent to the API when it fails.

import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Runs the project's preflight; returns false (with the exact fixes printed) when the run cannot start.
export async function preflightStep(s: RunSession): Promise<boolean> {
  printStep('Preflight + data pools (read-only)');
  try {
    const result = await s.ctx.adapter.preflight(s.ctx);
    s.rec.preflight = { ok: true, summary: result.summary };
    for (const line of result.summary) console.log(line);
    return true;
  } catch (e) {
    s.rec.preflight = { ok: false, summary: [], error: (e as Error).message };
    console.error(`\n${(e as Error).message}`);
    return false;
  }
}
