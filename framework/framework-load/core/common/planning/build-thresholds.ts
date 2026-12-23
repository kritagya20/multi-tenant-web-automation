// Builds k6 thresholds from the profile, the plan and the project registry. PURE (S3).
//
// - Abort metrics (invalid-test and defect counters) abort the run at the first occurrence (P9).
// - A per-step p95 threshold is registered only when a flow in the plan sends that step, or the step is sent by every
//   run (setup), so a level never "passes" a threshold it did not exercise (P10).
// - dropped_iterations is a budget: over it the offered load was not delivered (verdict INVALID).
import { flowsInPlan } from './build-plan.ts';
import type { Plan } from '../contracts/plan.ts';
import type { Profile } from '../contracts/profile.ts';
import type { ProjectDefinition } from '../contracts/project-definition.ts';

type ThresholdValue = string | { threshold: string; abortOnFail: boolean; delayAbortEval?: string };

/** step -> flows that send it ('*' = every run). Derived from the registry, replaces hand-kept maps. */
export function stepOwners(project: ProjectDefinition): Record<string, string[]> {
  const owners: Record<string, string[]> = {};
  for (const [step, spec] of Object.entries(project.steps)) owners[step] = spec.everyRun ? ['*'] : [];
  for (const [flow, spec] of Object.entries(project.flows)) {
    for (const step of spec.steps) {
      if (!owners[step]) throw new Error(`flow ${flow} lists step "${step}" which is not in the endpoint catalog`);
      if (owners[step][0] !== '*') owners[step].push(flow);
    }
  }
  return owners;
}

// Builds k6 pass marks for a plan: abort counters, error rates and p95 per step actually sent.
export function buildThresholds(
  profile: Profile,
  plan: Plan,
  project: ProjectDefinition,
  extra: Record<string, ThresholdValue[]> = {}
): Record<string, ThresholdValue[]> {
  const t = profile.thresholds;
  const smoke = plan.level.mode === 'smoke';
  const flows = flowsInPlan(plan);
  const thresholds: Record<string, ThresholdValue[]> = {};
  for (const m of project.abortMetrics) thresholds[m.name] = [{ threshold: 'count<1', abortOnFail: true }];
  thresholds.pool_exhausted = [{ threshold: 'count<1', abortOnFail: true }];
  thresholds.unexpected_response = smoke
    ? ['rate<=0']
    : [
        `rate<${t.unexpectedResponseRateMax}`,
        { threshold: `rate<${t.abortWhenUnexpectedRateAbove}`, abortOnFail: true, delayAbortEval: t.abortDelay },
      ];
  thresholds.flow_success = [smoke ? 'rate>0.999' : `rate>${t.flowSuccessRateMin}`];
  thresholds.checks = ['rate>0.99'];
  thresholds.dropped_iterations = [`count<=${t.maxDroppedIterations ?? 0}`];
  Object.assign(thresholds, extra);
  // Observation-only submetrics so the summary (and run.json) carry per-flow outcomes. Always pass.
  for (const flow of flows) {
    thresholds[`flow_success{flow:${flow}}`] = ['rate>=0'];
    thresholds[`flow_failure{flow:${flow}}`] = ['count>=0'];
  }
  const owners = stepOwners(project);
  for (const [step, ms] of Object.entries(t.stepP95Ms || {})) {
    const o = owners[step];
    if (!o) throw new Error(`thresholds.stepP95Ms has unknown step "${step}" (known: ${Object.keys(owners).join(', ')})`);
    if (o[0] === '*' || o.some((f) => flows.has(f))) thresholds[`http_req_duration{step:${step}}`] = [`p(95)<${ms}`];
  }
  return thresholds;
}
