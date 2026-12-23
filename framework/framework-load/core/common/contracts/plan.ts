// Contract: what the planner produces (k6 scenarios, consumable budget and slices). Shapes only.
import type { Level } from './profile.ts';

/** k6 scenario object as produced by the planner (subset of k6 options.scenarios values). */
export interface Scenario {
  executor: string;
  exec: string;
  tags?: Record<string, string>;
  [field: string]: unknown;
}

export interface Slice {
  offset: number;
  need: number;
  unitsPerIteration: number;
}

export interface Budget {
  partitions: number;
  margin: number;
  kinds: Record<string, { perPartition: number; slices: Record<string, Slice> }>;
}

export interface Plan {
  level: Level;
  scenarios: Record<string, Scenario>;
  iterations: Record<string, number>;
  budget: Budget;
  warnings: string[];
  skipped?: string[];
}
