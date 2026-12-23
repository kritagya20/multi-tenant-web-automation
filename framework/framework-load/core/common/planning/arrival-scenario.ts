// Sizes one k6 arrival-rate scenario and counts the iterations a staged rate produces.
import { parseDurationSeconds, formatSeconds } from '../units/duration.ts';
import type { Scenario } from '../contracts/plan.ts';
import type { Stage } from '../contracts/profile.ts';

/** Area under a linearly ramped arrival-rate curve, in iterations, for a per-hour base rate. */
export function iterationsForStages(perHourBase: number, stages: Stage[]): number {
  let prev = 0;
  let total = 0;
  for (const st of stages) {
    const seconds = parseDurationSeconds(st.duration);
    const cur = perHourBase * st.factor;
    total += ((prev + cur) / 2) * (seconds / 3600);
    prev = cur;
  }
  return total;
}

// Total length of a level's stages in seconds.
export function totalStageSeconds(stages: Stage[]): number {
  return stages.reduce((a, st) => a + parseDurationSeconds(st.duration), 0);
}

// Builds one k6 arrival-rate scenario sized to the peak rate and the flow's duration.
export function arrivalScenario(
  exec: string,
  perHourBase: number,
  stages: Stage[],
  estSeconds: number,
  safetyMaxVUs: number
): Scenario | null {
  const k6Stages = stages.map((st) => ({ duration: st.duration, target: Math.round(perHourBase * st.factor) }));
  const peakPerHour = Math.max(0, ...k6Stages.map((s) => s.target));
  if (peakPerHour === 0) return null;
  const preAllocatedVUs = Math.min(safetyMaxVUs, Math.ceil((peakPerHour / 3600) * estSeconds * 1.5) + 1);
  const maxVUs = Math.min(safetyMaxVUs, Math.max(preAllocatedVUs * 4, preAllocatedVUs + 5));
  return {
    executor: 'ramping-arrival-rate',
    exec,
    startRate: 0,
    timeUnit: '1h',
    preAllocatedVUs,
    maxVUs,
    stages: k6Stages,
    gracefulStop: formatSeconds(Math.max(30, estSeconds * 2)),
    tags: { flow: exec },
  };
}
