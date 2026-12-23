// Contract: the project-specific load semantics the core planner calls (rates, fixed scenarios, consumers). Shapes only.
import type { Level } from './profile.ts';
import type { Scenario } from './plan.ts';

export interface RateRequest {
  flow: string;
  perHour: number;
}

export interface FixedScenario {
  name: string;
  flow: string;
  scenario: Scenario;
  iterations: number;
}

export interface Consumer {
  kind: string;
  flow: string;
  unitsPerIteration: number;
}

/** Project-specific load semantics. The core planner calls it; it never knows what a partition or an iteration means for the app. */
export interface WorkloadModel {
  allFlows: readonly string[];
  /** Errors for the project's own level fields. `where` is e.g. "levels.L1". */
  validateLevel(level: Level, where: string): string[];
  /** Number of independent partitions (for example branches, accounts or tenants) the level runs on. */
  partitions(level: Level): number;
  /** Arrival-rate flows for a load level, in scenario order. */
  rates(level: Level): RateRequest[];
  /** Non-arrival scenarios (races, storms) for a load level, after the rate flows. */
  fixed(level: Level, ctx: { partitions: number; safetyMaxVUs: number }): FixedScenario[];
  /** Flows that consume units, in slice order, for this level. */
  consumers(level: Level): Consumer[];
}
