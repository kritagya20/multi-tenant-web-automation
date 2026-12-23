// Run step 2: refill consumable data for the partitions the data policy covers, before any load is measured.

import { loadPolicy } from '../../data/data-policy.ts';
import { seedData } from '../../data/seed-runner.ts';
import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Seeds the deficits when the policy allows it; returns false when seeding was needed and failed.
export async function dataStep(s: RunSession): Promise<boolean> {
  const { ctx } = s;
  const { policy, problem } = loadPolicy(ctx);
  if (!(ctx.adapter.data && policy && !problem && policy.autoRefillBeforeRun)) {
    s.rec.data = { ok: true, skipped: `refill not active: ${problem || 'autoRefillBeforeRun=false'}`, seededUnits: 0, messages: [] };
    return true;
  }
  printStep('Data refill (policy)');
  const inPolicy = ctx.partitionIds.filter((id) => policy.partitions.includes(id));
  if (!inPolicy.length) {
    s.rec.data = {
      ok: true,
      skipped: 'no partition of this run is in data-policy.json partitions: refill skipped (the pools step judges supply)',
      seededUnits: 0,
      messages: [],
    };
    return true;
  }
  const report = await seedData({ ...ctx, partitionIds: inPolicy }, { apply: true, campaignId: s.runId });
  s.rec.data = { ok: report.ok, seededUnits: report.seededUnits, messages: report.messages };
  return report.ok;
}
