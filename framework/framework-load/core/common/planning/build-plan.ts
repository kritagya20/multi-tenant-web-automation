// Builds the full run plan (scenarios, iterations, budget) for a level and drops skipped flows.
import { formatSeconds } from '../units/duration.ts';
import type { Plan, Scenario } from '../contracts/plan.ts';
import type { Profile } from '../contracts/profile.ts';
import type { WorkloadModel } from '../contracts/workload-model.ts';
import { arrivalScenario, iterationsForStages } from './arrival-scenario.ts';
import { buildBudget } from './build-budget.ts';
import { resolveLevel } from './resolve-level.ts';

// Builds scenarios, expected iterations and budget for a level before skipped flows are removed.
function buildPlanUnfiltered(profile: Profile, levelName: string, model: WorkloadModel, availablePartitions?: number): Plan {
  const level = resolveLevel(profile, levelName);
  const safetyMaxVUs = (profile.safety && profile.safety.maxVUs) || 100;
  const est = level.estimatedIterationSeconds || {};
  const warnings: string[] = [];
  const scenarios: Record<string, Scenario> = {};
  const iterations: Record<string, number> = {};
  const partitions = model.partitions(level);
  if (availablePartitions !== undefined && availablePartitions < partitions) {
    throw new Error(`Level ${levelName} needs ${partitions} partitions (partitions) but the fixtures define only ${availablePartitions}.`);
  }
  if (level.mode === 'smoke') {
    let offset = 0;
    for (const flow of level.smokeFlows || []) {
      const maxDuration = (est[flow] || 15) * 3 + 15;
      scenarios[`smoke_${flow}`] = {
        executor: 'per-vu-iterations',
        exec: flow,
        vus: 1,
        iterations: 1,
        startTime: formatSeconds(offset),
        maxDuration: formatSeconds(maxDuration),
        gracefulStop: '10s',
        tags: { flow },
      };
      iterations[flow] = 1;
      offset += maxDuration + 10;
    }
  } else {
    const stages = level.stages || [];
    for (const r of model.rates(level)) {
      const sc = arrivalScenario(r.flow, r.perHour, stages, est[r.flow] || 15, safetyMaxVUs);
      if (sc) {
        scenarios[r.flow] = sc;
        iterations[r.flow] = iterationsForStages(r.perHour, stages);
      }
    }
    for (const f of model.fixed(level, { partitions, safetyMaxVUs })) {
      scenarios[f.name] = f.scenario;
      iterations[f.flow] = f.iterations;
    }
    const totalMax = Object.values(scenarios).reduce((a, sc) => a + Number(sc.maxVUs || sc.vus || 0), 0);
    if (totalMax > safetyMaxVUs) {
      warnings.push(`Sum of scenario maxVUs (${totalMax}) exceeds safety.maxVUs (${safetyMaxVUs}); each scenario is capped individually.`);
    }
  }
  return { level, scenarios, iterations, budget: buildBudget(level, model, iterations), warnings };
}

/**
 * Full run plan. skipFlows leaves flows out of this run; k6 and the pool step must receive the same list so their
 * budgets agree (the CLI passes SKIP_FLOWS to both).
 */
export function buildPlan(
  profile: Profile,
  levelName: string,
  model: WorkloadModel,
  opts: { availablePartitions?: number; skipFlows?: string[] } = {}
): Plan {
  const plan = buildPlanUnfiltered(profile, levelName, model, opts.availablePartitions);
  const skip = new Set((opts.skipFlows || []).map((f) => String(f).trim()).filter(Boolean));
  if (!skip.size) return plan;
  const unknown = [...skip].filter((f) => !model.allFlows.includes(f));
  if (unknown.length) throw new Error(`SKIP_FLOWS has unknown flows: ${unknown.join(', ')} (known: ${model.allFlows.join(', ')})`);
  for (const [name, sc] of Object.entries(plan.scenarios)) if (skip.has(sc.exec)) delete plan.scenarios[name];
  for (const f of skip) delete plan.iterations[f];
  plan.budget = buildBudget(plan.level, model, plan.iterations);
  plan.skipped = [...skip];
  plan.warnings.push(`flows skipped for this run: ${plan.skipped.join(', ')}`);
  return plan;
}

// The set of flow names a plan will run.
export function flowsInPlan(plan: Plan): Set<string> {
  return new Set(Object.values(plan.scenarios).map((sc) => sc.exec));
}
