// Gives an iteration its own consumable units from the planner budget, or counts pool exhaustion; never reuses units.

import exec from 'k6/execution';
import { CORE } from '../reporting/core-metrics.ts';
import { allocateUnits } from '../../common/planning/allocate-units.ts';
import type { Budget } from '../../common/contracts/plan.ts';

/** Units reserved for this iteration, or null (counted) when the flow's slice is used up. Never reuses units. */
export function allocate<T>(
  budget: Budget,
  kind: string,
  flow: string,
  pools: readonly (readonly T[])[]
): { partition: number; k: number; items: T[] } | null {
  const iteration = exec.scenario.iterationInTest;
  const a = allocateUnits(budget, kind, flow, iteration);
  const k = Math.floor(iteration / budget.partitions);
  if (!a || !a.indexes) {
    CORE.poolExhausted.add(1, { flow });
    return null;
  }
  const pool = pools[a.partition] || [];
  const items: T[] = [];
  for (const idx of a.indexes) {
    if (idx >= pool.length) {
      CORE.poolExhausted.add(1, { flow });
      return null;
    }
    items.push(pool[idx] as T);
  }
  return { partition: a.partition, k, items };
}

/** Partition and per-partition sequence number for flows that consume nothing. */
export function partitionForIteration(budget: Budget): { partition: number; k: number } {
  const iteration = exec.scenario.iterationInTest;
  return { partition: iteration % budget.partitions, k: Math.floor(iteration / budget.partitions) };
}
