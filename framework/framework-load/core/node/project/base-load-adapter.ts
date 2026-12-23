// The base class of an app's adapter. It answers everything an app without partitions, fixtures or data seeding has nothing to
// say about; an app overrides what it does have. How to check a run is never defaulted: each app has to decide it.
//
//   class ShopLoadAdapter extends BaseLoadAdapter {
//     readonly definition = PROJECT;
//     readonly workload = WORKLOAD;
//     async reconcile(ctx: Ctx) { ... }
//   }
//   export default new ShopLoadAdapter(path.resolve(import.meta.dirname, '..'));

import type { Plan } from '../../common/contracts/plan.ts';
import type { Profile } from '../../common/contracts/profile.ts';
import type { ProjectDefinition } from '../../common/contracts/project-definition.ts';
import type { WorkloadModel } from '../../common/contracts/workload-model.ts';
import type { Args } from '../infra/command-line-args.ts';
import { rel } from '../infra/file-walk.ts';
import type {
  CheckResult,
  Ctx,
  DataAdapter,
  NodeAdapter,
  PreRunReport,
  ReportingAdapter,
  StandardsSpec,
  ToolSpec,
} from './adapter-contract.ts';

export abstract class BaseLoadAdapter implements NodeAdapter {
  abstract readonly definition: ProjectDefinition;
  abstract readonly workload: WorkloadModel;
  readonly dir: string;
  /** App-specific k6 tools (perf <tool> <action>); none by default. */
  readonly tools: Record<string, ToolSpec> = {};
  declare readonly data?: DataAdapter;
  declare readonly reporting?: ReportingAdapter;

  /** `dir` is the app's load folder (absolute). */
  constructor(dir: string) {
    this.dir = dir;
  }

  /** Post-run correctness checks over the run window (read-only). */
  abstract reconcile(ctx: Ctx, window: { start: string; end: string }, counters: Record<string, number>): Promise<CheckResult[]>;

  /** Cleanup of leftovers before a run (see NodeAdapter.preRun). */
  preRun?(ctx: Ctx, run: { runId: string; dir: string }): Promise<PreRunReport>;

  /** Starts the offline mock (see NodeAdapter.startMock). */
  startMock?(port: number): Promise<() => Promise<void>>;

  /** Nothing to look up before the run. */
  async preflight(_ctx: Ctx): Promise<{ summary: string[]; pools: Record<string, unknown> }> {
    return { summary: ['  nothing to prepare'], pools: {} };
  }

  /** No thresholds besides the profile's. */
  extraThresholds(_profile: Profile, _plan: Plan): Record<string, string[]> {
    return {};
  }

  /** One partition: the whole system. */
  availablePartitions(_envName: string, _args: Args): number {
    return 1;
  }

  /** Partition ids 1 to `count`. */
  partitionIds(_envName: string, _args: Args, count: number): number[] {
    return Array.from({ length: count }, (_unused, i) => i + 1);
  }

  /** No fixtures, so nothing can be wrong with them. */
  validateFixtures(_envName: string, _count: number): string[] | null {
    return [];
  }

  /** The folders of the app-load template. */
  get standards(): StandardsSpec {
    const folder = rel(this.dir);
    return {
      pureFolders: [`${folder}/definition/`],
      apiDir: `${folder}/k6/requests`,
      flowsDir: `${folder}/flows`,
      k6Entry: `${folder}/${this.definition.paths.k6Entry}`,
      metricFiles: [],
      sleepFiles: [],
    };
  }
}
