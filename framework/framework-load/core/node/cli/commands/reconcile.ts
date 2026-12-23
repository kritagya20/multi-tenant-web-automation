// perf reconcile --run <id>: re-runs the read-only correctness checks for a recorded run and updates its verdict.

import type { Ctx } from '../../project/adapter-contract.ts';
import { finalizeVerdict } from '../../record/verdict-writer.ts';
import { writeArtifacts } from '../../report/write-artifacts.ts';
import { loadRecord } from '../load-record.ts';
import { withMock } from '../with-mock.ts';

// Replays the project's reconcile checks over the run's recorded window and rewrites the report files.
export function reconcileCommand(ctx: Ctx): Promise<number> {
  return withMock(ctx, async () => {
    const { dir, rec } = loadRecord(ctx, String(ctx.args.run));
    const meta = rec.meta as { window: { start: string; end: string }; partitions: number[] };
    const results = await ctx.adapter.reconcile({ ...ctx, partitionIds: meta.partitions }, meta.window, rec.load.counters);
    for (const r of results) console.log(`  [${r.status.padEnd(4)}] ${r.id.padEnd(4)} ${r.message}`);
    const status = results.some((r) => r.status === 'FAIL') ? 'FAIL' : 'PASS';
    const updated = finalizeVerdict(ctx, { ...rec, correctness: { status, results } }, true);
    writeArtifacts(dir, updated);
    console.log(`\nReconciliation: ${updated.correctness.status}; verdict ${updated.verdict.verdict}`);
    return updated.correctness.status === 'FAIL' ? 1 : 0;
  });
}
