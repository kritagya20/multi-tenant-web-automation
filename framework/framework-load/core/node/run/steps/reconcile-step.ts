// Run step 5: read-only correctness checks over the run window (the books must be right after the load).

import fs from 'node:fs';
import path from 'node:path';
import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Runs the project's reconcile checks and records PASS/FAIL, SKIPPED or ERROR.
export async function reconcileStep(s: RunSession): Promise<void> {
  if (!s.reconcileRequired) {
    s.rec.correctness = { status: 'SKIPPED', results: [] };
    return;
  }
  if (!s.rec.load.ran) return;
  printStep('Reconciliation (read-only)');
  try {
    const window = { start: s.window.start, end: s.window.end as string };
    const results = await s.ctx.adapter.reconcile(s.ctx, window, s.rec.load.counters);
    s.rec.correctness = { status: results.some((r) => r.status === 'FAIL') ? 'FAIL' : 'PASS', results };
    for (const r of results) console.log(`  [${r.status.padEnd(4)}] ${r.id.padEnd(4)} ${r.message}`);
    fs.writeFileSync(path.join(s.dir, 'reconcile.json'), JSON.stringify({ window, results }, null, 2));
  } catch (e) {
    s.rec.correctness = { status: 'ERROR', results: [], error: (e as Error).message };
    console.error(`  reconcile could not run: ${(e as Error).message}`);
  }
}
