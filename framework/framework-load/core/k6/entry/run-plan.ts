// The parts of a k6 entry script that are the same for every app: validate the profile, build the plan, refuse an unconfirmed
// or empty run, assemble the k6 options and write the end-of-run summary.

import { buildPlan } from '../../common/planning/build-plan.ts';
import { buildThresholds } from '../../common/planning/build-thresholds.ts';
import { validateProfile } from '../../common/planning/validate-profile.ts';
import type { Plan } from '../../common/contracts/plan.ts';
import type { Profile } from '../../common/contracts/profile.ts';
import type { ProjectDefinition } from '../../common/contracts/project-definition.ts';
import type { WorkloadModel } from '../../common/contracts/workload-model.ts';
import { parseNameList } from '../../common/units/lists.ts';
import { textSummary, withoutSetupData } from '../reporting/console-summary.ts';

/** Validates the profile against the app's workload model and builds the plan of the chosen level (LEVEL, SKIP_FLOWS from the environment). */
export function planRun(input: { profile: Profile; workload: WorkloadModel; availablePartitions: number }): {
  levelName: string;
  plan: Plan;
} {
  const { profile, workload, availablePartitions } = input;
  const errors = validateProfile(profile, workload);
  if (errors.length) throw new Error(`profile is invalid:\n - ${errors.join('\n - ')}`);
  const levelName = __ENV.LEVEL || profile.activeLevel;
  const plan = buildPlan(profile, levelName, workload, { availablePartitions, skipFlows: parseNameList(__ENV.SKIP_FLOWS) });
  return { levelName, plan };
}

/** Stops a run that needs a confirmation it did not get, or that would send nothing. */
export function assertRunAllowed(plan: Plan, levelName: string): void {
  if (plan.level.requiresConfirm && __ENV.CONFIRM !== 'YES')
    throw new Error(`Level ${levelName} requires confirmation (perf run --confirm). Announce the run to the team first.`);
  if (Object.keys(plan.scenarios).length === 0) throw new Error(`Level ${levelName} produces no scenarios (all rates are 0).`);
}

/** The k6 options of a run: scenarios and thresholds from the plan, timeouts from the profile, run tags. */
export function buildRunOptions(input: {
  profile: Profile;
  plan: Plan;
  project: ProjectDefinition;
  extraThresholds: Record<string, string[]>;
  userAgent: string;
  runId: string;
  envName: string;
  levelName: string;
}) {
  const { profile, plan, project } = input;
  return {
    scenarios: plan.scenarios,
    thresholds: buildThresholds(profile, plan, project, input.extraThresholds),
    setupTimeout: profile.safety.setupTimeout,
    teardownTimeout: profile.safety.teardownTimeout,
    summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'],
    userAgent: input.userAgent,
    tags: { run_id: input.runId, level: input.levelName, env: input.envName },
  };
}

/** The k6 handleSummary of a run: writes summary.json (meta, plan, measured data) into REPORT_DIR and returns the console summary. */
export function makeSummaryHandler(input: {
  title: string;
  runId: string;
  envName: string;
  levelName: string;
  plan: Plan;
  project: ProjectDefinition;
  extraTrends?: { name: string; label: string }[];
}) {
  const meta = { title: input.title, runId: input.runId, env: input.envName, level: input.levelName };
  // k6 calls this once at the end of the run with every measured metric.
  return function handleSummary(data: { metrics?: Record<string, never> }) {
    const dir = __ENV.REPORT_DIR || 'reports';
    return {
      [`${dir}/summary.json`]: JSON.stringify(
        {
          meta,
          plan: {
            scenarios: input.plan.scenarios,
            budget: input.plan.budget,
            iterations: input.plan.iterations,
            skipped: input.plan.skipped || [],
          },
          data: withoutSetupData(data as Record<string, unknown>),
        },
        null,
        2
      ),
      stdout: textSummary(data, meta, input.project.summaryCounters, input.extraTrends || []),
    };
  };
}
