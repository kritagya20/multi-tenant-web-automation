// Seeds the deficits through the project's seed endpoint within the data policy, then verifies by re-measuring supply.
// Refuses (nothing written) when the endpoint is not AVAILABLE (except on a mock data source), the policy forbids it,
// or the daily cap would be exceeded. A failed seed call is never retried.

import type { Ctx, DataAdapter, SeedLine } from '../project/adapter-contract.ts';
import { chunk, planData, printDataPlan } from './data-plan.ts';
import type { DataRow } from './data-plan.ts';
import type { Policy } from './data-policy.ts';
import { appendLedger, unitsSeededToday } from './seed-ledger.ts';
import { verifySeeded } from './seed-verification.ts';
import { str } from '../infra/command-line-args.ts';

export interface SeedReport {
  ok: boolean;
  seededUnits: number;
  messages: string[];
}

interface SeedOptions {
  apply: boolean;
  campaignId: string;
  log?: (s: string) => void;
}

// A refusal: nothing was written.
const refusal = (...messages: string[]): SeedReport => ({ ok: false, seededUnits: 0, messages });

// Returns the reason seeding must not happen, or null when every check passes.
function refusalReason(ctx: Ctx, rows: DataRow[], policy: Policy, api: ReturnType<DataAdapter['seedApi']>): SeedReport | null {
  const refused = rows.filter((r) => r.refused);
  if (refused.length) return refusal(...refused.map((r) => `partition ${r.partition}: ${r.refused}`));
  if (api.status !== 'AVAILABLE' && ctx.env.dataSource !== 'mock') {
    return refusal(
      `seed endpoint status is ${api.status} (config/seed-api.json). Set it to AVAILABLE once the dev team delivers the endpoint and its fields are confirmed.`
    );
  }
  const total = rows.reduce((a, r) => a + r.deficit, 0);
  const already = unitsSeededToday(ctx);
  if (already + total > policy.maxUnitsPerDay) {
    return refusal(
      `daily cap: ${already} units seeded today + ${total} requested > maxUnitsPerDay ${policy.maxUnitsPerDay} (data-policy.json)`
    );
  }
  return null;
}

// Sends the seed calls of one partition (chunked by the endpoint's cap); stops at the first failed call.
async function seedStoreCalls(
  ctx: Ctx,
  data: DataAdapter,
  row: DataRow,
  campaignId: string
): Promise<{ seededUnits: number; byItem: Record<string, number>; error?: string }> {
  const calls = chunk(row.lines, data.seedApi().maxUnitsPerCall);
  const byItem: Record<string, number> = {};
  let seededUnits = 0;
  for (let i = 0; i < calls.length; i++) {
    const lines = calls[i] as SeedLine[];
    const key = `${campaignId}:${row.partition}:${i}`;
    appendLedger(ctx, { event: 'seed_requested', campaignId, partition: row.partition, code: row.code, lines, idempotencyKey: key });
    const out = await data.seed(ctx, row.partition, row.code as string, lines, key);
    if (!out.ok) {
      appendLedger(ctx, {
        event: 'seed_failed',
        campaignId,
        partition: row.partition,
        status: out.status,
        requestId: out.requestId,
        idempotencyKey: key,
        message: out.message,
      });
      return {
        seededUnits,
        byItem,
        error: `partition ${row.partition}: seed call ${i + 1}/${calls.length} failed (status ${out.status}, request ${out.requestId}): ${out.message}`,
      };
    }
    const units = lines.reduce((a, l) => a + l.quantity, 0);
    appendLedger(ctx, {
      event: 'seed_done',
      campaignId,
      partition: row.partition,
      status: out.status,
      requestId: out.requestId,
      idempotencyKey: key,
      seededUnits: units,
      lines,
    });
    for (const l of lines) byItem[l.itemCode] = (byItem[l.itemCode] || 0) + l.quantity;
    seededUnits += units;
  }
  return { seededUnits, byItem };
}

// Seeds every partition that has a deficit, verifies each, and reports.
export async function seedData(ctx: Ctx, opts: SeedOptions): Promise<SeedReport> {
  const log = opts.log || console.log;
  const data = ctx.adapter.data;
  const plan = await planData(ctx);
  printDataPlan(plan, log);
  const todo = plan.rows.filter((r) => r.deficit > 0);
  if (!todo.length) return { ok: true, seededUnits: 0, messages: ['no seeding needed'] };
  if (!data || !plan.policy) return refusal(plan.policyProblem || 'no data adapter');
  const reason = refusalReason(ctx, todo, plan.policy, data.seedApi());
  if (reason) return reason;
  if (!opts.apply) {
    log(
      `\nDry run: would seed ${todo.reduce((a, r) => a + r.deficit, 0)} units in ${todo.length} partition(s). Re-run with --apply to write.`
    );
    return { ok: true, seededUnits: 0, messages: ['dry run'] };
  }
  const messages: string[] = [];
  let seededUnits = 0;
  let ok = true;
  for (const row of todo) {
    const sent = await seedStoreCalls(ctx, data, row, opts.campaignId);
    seededUnits += sent.seededUnits;
    if (sent.error) {
      ok = false;
      messages.push(sent.error);
    }
    if (!Object.keys(sent.byItem).length) continue;
    const check = await verifySeeded(ctx, row.partition, row.supply, sent.byItem, opts.campaignId);
    if (check.verified) messages.push(`partition ${row.partition}: seeded and verified (${check.detail})`);
    else {
      ok = false;
      messages.push(
        `partition ${row.partition}: seed NOT verified after ${data.seedApi().verify.pollSeconds}s (${check.detail}). Check the endpoint and the partition's available units before running.`
      );
    }
  }
  for (const m of messages) log(`  ${m}`);
  return { ok, seededUnits, messages };
}

// Returns the --campaign value, or a generated id used in the idempotency keys.
export function campaignIdFrom(args: Record<string, unknown>, fallback: string): string {
  return str(args.campaign) || fallback;
}
