// Gives each iteration its own units from its flow slice; never reuses a unit.
import type { Budget, Slice } from '../contracts/plan.ts';

/**
 * Maps a flow iteration to a partition and its unit indexes inside that partition's pool.
 * Returns null when the flow has no slice, and { indexes: null } when its slice is exhausted: the caller must count
 * that and stop, never reuse units.
 */
export function allocateUnits(
  budget: Budget,
  kind: string,
  flow: string,
  iterationInTest: number
): { partition: number; indexes: number[] | null } | null {
  const slice: Slice | undefined = budget.kinds[kind] && budget.kinds[kind].slices[flow];
  if (!slice) return null;
  const partition = iterationInTest % budget.partitions;
  const k = Math.floor(iterationInTest / budget.partitions);
  const first = k * slice.unitsPerIteration;
  if (first + slice.unitsPerIteration > slice.need) return { partition, indexes: null };
  const indexes: number[] = [];
  for (let j = 0; j < slice.unitsPerIteration; j++) indexes.push(slice.offset + first + j);
  return { partition, indexes };
}
