// Demand versus supply per partition and the seed lines needed to close the gap.

import { unitsPerPartition } from '../../common/planning/build-budget.ts';
import type { Ctx, SeedLine } from '../project/adapter-contract.ts';
import { loadPolicy } from './data-policy.ts';
import type { Policy } from './data-policy.ts';

export interface DataRow {
  partition: number;
  code: string | null;
  need: number;
  target: number;
  supply: Record<string, number>;
  supplyTotal: number;
  deficit: number;
  lines: SeedLine[];
  refused: string | null;
}

export interface DataPlan {
  kind: string;
  policy: Policy | null;
  policyProblem: string | null;
  rows: DataRow[];
}

/** Splits `units` evenly across items (remainder to the first ones). */
export function spread(units: number, items: string[]): SeedLine[] {
  const base = Math.floor(units / items.length);
  const rest = units % items.length;
  return items.map((itemCode, i) => ({ itemCode, quantity: base + (i < rest ? 1 : 0) })).filter((l) => l.quantity > 0);
}

/** Chunks lines so each call stays under the per-call cap. */
export function chunk(lines: SeedLine[], maxUnitsPerCall: number): SeedLine[][] {
  const calls: SeedLine[][] = [];
  let cur: SeedLine[] = [];
  let curUnits = 0;
  for (const l of lines) {
    let left = l.quantity;
    while (left > 0) {
      const take = Math.min(left, maxUnitsPerCall - curUnits);
      cur.push({ itemCode: l.itemCode, quantity: take });
      curUnits += take;
      left -= take;
      if (curUnits === maxUnitsPerCall) {
        calls.push(cur);
        cur = [];
        curUnits = 0;
      }
    }
  }
  if (cur.length) calls.push(cur);
  return calls;
}

// Compares units needed with available supply per partition and decides what to seed.
export async function planData(ctx: Ctx): Promise<DataPlan> {
  const data = ctx.adapter.data;
  if (!data) return { kind: '-', policy: null, policyProblem: `project ${ctx.adapter.definition.id} has no data adapter`, rows: [] };
  const { policy, problem } = loadPolicy(ctx);
  const need = unitsPerPartition(ctx.plan.budget, data.kind);
  const factor = policy ? policy.refillFactor : 1;
  const target = Math.ceil(need * factor);
  const items = policy ? policy.items : [];
  const supply = items.length && ctx.partitionIds.length ? await data.supply(ctx, ctx.partitionIds, items) : {};
  const codes = ctx.partitionIds.length && !problem ? await data.partitionCodes(ctx, ctx.partitionIds) : {};
  const rows: DataRow[] = ctx.partitionIds.map((partition) => {
    const s = supply[partition] || {};
    const supplyTotal = Object.values(s).reduce((a, b) => a + b, 0);
    // Seed only when below the level's need; then refill to the target (min/max policy).
    const deficit = need > 0 && supplyTotal < need ? target - supplyTotal : 0;
    let refused: string | null = problem;
    if (!refused && deficit > 0 && !(policy as Policy).partitions.includes(partition))
      refused = `partition ${partition} is not in data-policy.json partitions for env ${ctx.envName}`;
    if (!refused && deficit > 0 && !codes[partition]) refused = `no partition code found for partition ${partition}`;
    return {
      partition,
      code: codes[partition] || null,
      need,
      target,
      supply: s,
      supplyTotal,
      deficit,
      lines: deficit > 0 ? spread(deficit, items) : [],
      refused,
    };
  });
  return { kind: data.kind, policy, policyProblem: problem, rows };
}

// Prints the data plan: need, supply and the seed (or refusal) decided for each partition.
export function printDataPlan(dp: DataPlan, log: (s: string) => void = console.log): void {
  log(
    `\nData plan (${dp.kind}): ${dp.policy ? `refill factor x${dp.policy.refillFactor}, items ${dp.policy.items.join(', ')}` : 'no policy'}`
  );
  if (dp.policyProblem) log(`  policy: ${dp.policyProblem}`);
  for (const r of dp.rows) {
    const per =
      Object.entries(r.supply)
        .map(([k, v]) => `${k}=${v}`)
        .join(' ') || '-';
    const has =
      dp.policyProblem && !Object.keys(r.supply).length ? 'supply not measured (no policy items)' : `has ${r.supplyTotal} [${per}]`;
    const action =
      r.deficit > 0
        ? r.refused
          ? `REFUSED: ${r.refused}`
          : `seed ${r.deficit} (${r.lines.map((l) => `${l.itemCode} x${l.quantity}`).join(', ')})`
        : 'ok, no seeding needed';
    log(`  partition ${r.partition}${r.code ? ` (${r.code})` : ''}: needs ${r.need}, ${has} -> ${action}`);
  }
}
