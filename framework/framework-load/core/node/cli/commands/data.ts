// perf data plan | perf data seed: units the level needs versus units available, and seeding the deficit within the data policy.

import { planData, printDataPlan } from '../../data/data-plan.ts';
import { campaignIdFrom, seedData } from '../../data/seed-runner.ts';
import type { Ctx } from '../../project/adapter-contract.ts';
import { withMock } from '../with-mock.ts';

// A readable default campaign id such as seed-20261116164703.
function defaultCampaignId(): string {
  const stamp = new Date()
    .toISOString()
    .replace(/[-:T.Z]/g, '')
    .slice(0, 14);
  return `seed-${stamp}`;
}

// Handles `data plan` (read-only) and `data seed [--apply]`.
export function dataCommand(ctx: Ctx, sub?: string): Promise<number> {
  return withMock(ctx, async () => {
    if (sub === 'plan') {
      printDataPlan(await planData(ctx));
      return 0;
    }
    if (sub === 'seed') {
      const report = await seedData(ctx, { apply: Boolean(ctx.args.apply), campaignId: campaignIdFrom(ctx.args, defaultCampaignId()) });
      if (!report.ok) for (const m of report.messages) console.error(`  ${m}`);
      return report.ok ? 0 : 1;
    }
    throw new Error('usage: perf data plan | data seed [--apply]');
  });
}
