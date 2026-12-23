// Consumable budget: how many units each partition needs, as one slice per consuming flow.
import type { Budget } from '../contracts/plan.ts';
import type { Level } from '../contracts/profile.ts';
import type { WorkloadModel } from '../contracts/workload-model.ts';

export const BUDGET_MARGIN = 1.25;

// Works out how many consumable units each partition needs, split into one slice per consuming flow.
export function buildBudget(level: Level, model: WorkloadModel, iterations: Record<string, number>): Budget {
  const partitions = model.partitions(level);
  const margin = level.mode === 'smoke' ? 1 : BUDGET_MARGIN;
  const kinds: Budget['kinds'] = {};
  for (const c of model.consumers(level)) {
    const iters = iterations[c.flow] || 0;
    if (iters <= 0) continue;
    const kind = (kinds[c.kind] = kinds[c.kind] || { perPartition: 0, slices: {} });
    const perPartitionIterations = Math.ceil((iters * margin) / partitions);
    const need = Math.max(c.unitsPerIteration, perPartitionIterations * c.unitsPerIteration);
    kind.slices[c.flow] = { offset: kind.perPartition, need, unitsPerIteration: c.unitsPerIteration };
    kind.perPartition += need;
  }
  return { partitions, margin, kinds };
}

/** Units of `kind` a level needs per partition (0 when no flow consumes it). */
export function unitsPerPartition(budget: Budget, kind: string): number {
  return budget.kinds[kind] ? budget.kinds[kind].perPartition : 0;
}
