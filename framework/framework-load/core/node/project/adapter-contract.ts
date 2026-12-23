// Contract between the core control plane and a project adapter (what a project must provide). Shapes only.

import type { Plan } from '../../common/contracts/plan.ts';
import type { Profile } from '../../common/contracts/profile.ts';
import type { ProjectDefinition } from '../../common/contracts/project-definition.ts';
import type { WorkloadModel } from '../../common/contracts/workload-model.ts';
import type { ResolvedEnvironment } from '../../common/safety/environment-guard.ts';
import type { Args } from '../infra/command-line-args.ts';

export interface EnvConfig extends ResolvedEnvironment {
  /** Raw environment entry (allowedHosts, mockPort, defaults, ...). */
  raw: Record<string, any>;
}

export interface Ctx {
  adapter: NodeAdapter;
  envName: string;
  env: EnvConfig;
  /** The load profile (use case) of the run: <load folder>/profiles/<name>.json. */
  profileName: string;
  levelName: string;
  profile: Profile;
  plan: Plan;
  /** Partition ids (for example branch or account ids) the plan uses, in order. */
  partitionIds: number[];
  skipFlows: string[];
  args: Args;
}

export interface CheckResult {
  id: string;
  status: 'PASS' | 'WARN' | 'FAIL' | 'INFO';
  message: string;
  sample?: unknown[];
}

export interface SeedLine {
  itemCode: string;
  quantity: number;
}

export interface SeedOutcome {
  ok: boolean;
  status: number;
  requestId: string;
  idempotencyKey: string;
  message: string;
  response?: unknown;
}

export interface DataAdapter {
  /** Consumable kind the seed endpoint creates (must match a WorkloadModel consumer kind). */
  kind: string;
  /** Available units per item code at each partition (read-only). */
  supply(ctx: Ctx, partitionIds: number[], itemCodes: string[]): Promise<Record<number, Record<string, number>>>;
  /** Partition id -> code the seed endpoint takes (for example a partition code). */
  partitionCodes(ctx: Ctx, partitionIds: number[]): Promise<Record<number, string>>;
  /** One seed call. Must not retry a write on its own. */
  seed(ctx: Ctx, partitionId: number, code: string, lines: SeedLine[], idempotencyKey: string): Promise<SeedOutcome>;
  /** Endpoint config (status gate, caps). */
  seedApi(): { status: string; maxUnitsPerCall: number; verify: { pollSeconds: number; intervalSeconds: number } };
}

export interface ToolSpec {
  script: string;
  actions: string[];
  /** Node-side preparation before the k6 tool runs (for example, read-only expected identifiers). */
  prepare?: (ctx: Ctx, action: string) => Promise<void>;
  /** Extra environment for the tool from CLI args. */
  env?: (args: Args) => Record<string, string>;
}

export interface StandardsSpec {
  /** Folders whose files must stay pure (no k6/*, no node:* imports). Repo-relative, ending with a slash. */
  pureFolders: string[];
  /** Directory of request builders (S6 contract citation). Repo-relative. */
  apiDir: string;
  /** Directory of flow modules (S11). Repo-relative. */
  flowsDir: string;
  /** k6 entry that wraps flows (S11). Repo-relative. */
  k6Entry: string;
  /** Files allowed to construct k6 metrics besides core/k6/reporting/core-metrics.ts (S2). Repo-relative. */
  metricFiles: string[];
  /** The only file allowed to call sleep() besides core/k6/flow/think-time.ts (S4), if any. */
  sleepFiles: string[];
}

export interface PreRunReport {
  /** false stops the run before any load is sent (verdict INVALID). */
  ok: boolean;
  /** Why nothing was done (for example nothing in scope for this run). */
  skipped?: string;
  messages: string[];
  /** Named counts the project wants in run.json (for example found / removed / failed). */
  counts: Record<string, number>;
}

export interface NodeAdapter {
  definition: ProjectDefinition;
  workload: WorkloadModel;
  /** Absolute load folder of the app module (tenants/<t>/src/load/<a>, or tenants/<t>/<t>-<a>/src/load). */
  dir: string;
  extraThresholds(profile: Profile, plan: Plan): Record<string, string[]>;
  /** Number of partitions the fixtures provide for this env (after --partitions selection). */
  availablePartitions(envName: string, args: Args): number;
  /** Partition ids the plan uses (first N of the selection). */
  partitionIds(envName: string, args: Args, count: number): number[];
  /** Structural validation of fixtures for N partitions (errors) - gate G8. */
  validateFixtures(envName: string, count: number): string[] | null;
  /** Preflight + pools (read-only). Throws with the exact fix when the run cannot start. */
  preflight(ctx: Ctx): Promise<{ summary: string[]; pools: Record<string, unknown> }>;
  /** Post-run correctness checks over the run window (read-only). */
  reconcile(ctx: Ctx, window: { start: string; end: string }, counters: Record<string, number>): Promise<CheckResult[]>;
  data?: DataAdapter;
  /**
   * Optional cleanup of leftovers before a run (state earlier runs left behind that would distort this one). Runs after the
   * gates and before the data refill, for the run's partitions only. Must be safe to run every time and do nothing when
   * there is nothing to clean. `run.dir` is the run's report folder (a place for its log).
   */
  preRun?(ctx: Ctx, run: { runId: string; dir: string }): Promise<PreRunReport>;
  reporting?: ReportingAdapter;
  tools: Record<string, ToolSpec>;
  standards: StandardsSpec;
  /** Starts the offline mock for env "mock"; returns a stop function. */
  startMock?(port: number): Promise<() => Promise<void>>;
}

export interface ReportTableInput {
  title: string;
  description?: string;
  columns: string[];
  rows: Record<string, unknown>[];
  /** Larger browser sample allowance for high-volume child rows (for example, physical units). */
  large?: boolean;
}

export interface ReportingAdapter {
  /** Builds project-owned report tables; every database read must use the read-only database layer. */
  collect(
    ctx: Ctx,
    window: { start: string; end: string },
    telemetryFile: string | null,
    counters: Record<string, number>
  ): Promise<ReportingCollection>;
}

export interface ReportingCollection {
  tables: Record<string, ReportTableInput>;
  /** Capture/consistency problems; tables are still preserved for diagnosis. */
  issues?: string[];
}
