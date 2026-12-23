// Verifies a seed by re-measuring available supply read-only: the database is the judge, not the endpoint's answer.

import type { Ctx } from '../project/adapter-contract.ts';
import { appendLedger } from './seed-ledger.ts';

export interface VerifyResult {
  verified: boolean;
  /** Supply after seeding, per item code. */
  after: Record<string, number>;
  /** "CODE: before + seeded -> after" for each item, for messages. */
  detail: string;
}

// Waits for a short time.
const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

// Polls the supply of the seeded items until each rose by at least what was seeded, or the time runs out.
export async function verifySeeded(
  ctx: Ctx,
  partition: number,
  before: Record<string, number>,
  seeded: Record<string, number>,
  campaignId: string
): Promise<VerifyResult> {
  const data = ctx.adapter.data;
  if (!data) throw new Error('verifySeeded needs a data adapter');
  const api = data.seedApi();
  const deadline = Date.now() + api.verify.pollSeconds * 1000;
  let after: Record<string, number> = {};
  let verified = false;
  while (Date.now() <= deadline) {
    after = (await data.supply(ctx, [partition], Object.keys(seeded)))[partition] || {};
    verified = Object.entries(seeded).every(([code, q]) => (after[code] || 0) >= (before[code] || 0) + q);
    if (verified) break;
    await sleep(api.verify.intervalSeconds * 1000);
  }
  const detail = Object.entries(seeded)
    .map(([c, q]) => `${c}: ${before[c] || 0} + ${q} -> ${after[c] || 0}`)
    .join(', ');
  appendLedger(ctx, { event: verified ? 'seed_verified' : 'seed_unverified', campaignId, partition, before, seeded, after });
  return { verified, after, detail };
}
