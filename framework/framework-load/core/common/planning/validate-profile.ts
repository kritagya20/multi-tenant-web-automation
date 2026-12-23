// Validates a whole load profile and returns every error found.
import { parseDurationSeconds } from '../units/duration.ts';
import { isPlainObject } from '../units/objects.ts';
import type { Level, Profile } from '../contracts/profile.ts';
import type { WorkloadModel } from '../contracts/workload-model.ts';
import { resolveLevel } from './resolve-level.ts';

// Checks a load profile (levels, stages, pass marks, safety limits) and returns every error found.
export function validateProfile(profile: Profile, model: WorkloadModel): string[] {
  const errors: string[] = [];
  if (!isPlainObject(profile)) return ['load profile must be a JSON object'];
  if (!isPlainObject(profile.levels) || Object.keys(profile.levels).length === 0) return ['levels must be a non-empty object'];
  if (!profile.levels[profile.activeLevel]) errors.push(`activeLevel "${profile.activeLevel}" is not defined in levels`);
  for (const name of Object.keys(profile.levels)) {
    let level: Level;
    try {
      level = resolveLevel(profile, name);
    } catch (e) {
      errors.push((e as Error).message);
      continue;
    }
    const where = `levels.${name}`;
    if (!['smoke', 'load'].includes(level.mode)) errors.push(`${where}.mode must be "smoke" or "load"`);
    const think = level.thinkTimeSeconds || ({} as Level['thinkTimeSeconds']);
    if (!(think.min >= 0 && think.max >= think.min)) errors.push(`${where}.thinkTimeSeconds needs 0 <= min <= max`);
    if (level.mode === 'smoke') {
      if (!Array.isArray(level.smokeFlows) || level.smokeFlows.length === 0) errors.push(`${where}.smokeFlows must list at least one flow`);
      else for (const f of level.smokeFlows) if (!model.allFlows.includes(f)) errors.push(`${where}.smokeFlows has unknown flow "${f}"`);
    }
    if (level.mode === 'load') {
      if (!Array.isArray(level.stages) || level.stages.length === 0) errors.push(`${where}.stages must be a non-empty array`);
      else
        level.stages.forEach((st, i) => {
          try {
            parseDurationSeconds(st.duration);
          } catch (e) {
            errors.push(`${where}.stages[${i}]: ${(e as Error).message}`);
          }
          if (!(typeof st.factor === 'number' && st.factor >= 0)) errors.push(`${where}.stages[${i}].factor must be >= 0`);
        });
    }
    errors.push(...model.validateLevel(level, where));
  }
  const t = profile.thresholds || ({} as Profile['thresholds']);
  if (!isPlainObject(t.stepP95Ms)) errors.push('thresholds.stepP95Ms must be an object of step -> ms');
  for (const k of ['unexpectedResponseRateMax', 'flowSuccessRateMin', 'abortWhenUnexpectedRateAbove'] as const) {
    const v = t[k];
    if (!(typeof v === 'number' && v >= 0 && v <= 1)) errors.push(`thresholds.${k} must be a rate between 0 and 1`);
  }
  try {
    parseDurationSeconds(t.abortDelay);
  } catch (e) {
    errors.push(`thresholds.abortDelay: ${(e as Error).message}`);
  }
  if (t.maxDroppedIterations !== undefined && !(Number.isInteger(t.maxDroppedIterations) && t.maxDroppedIterations >= 0)) {
    errors.push('thresholds.maxDroppedIterations must be an integer >= 0');
  }
  if (
    t.generatorCpuMaxPercent !== undefined &&
    !(typeof t.generatorCpuMaxPercent === 'number' && t.generatorCpuMaxPercent > 0 && t.generatorCpuMaxPercent <= 100)
  ) {
    errors.push('thresholds.generatorCpuMaxPercent must be in (0, 100]');
  }
  const s = profile.safety || ({} as Profile['safety']);
  if (!(Number.isInteger(s.maxVUs) && s.maxVUs >= 1)) errors.push('safety.maxVUs must be an integer >= 1');
  if (!(typeof s.maxPoolAgeMinutes === 'number' && s.maxPoolAgeMinutes > 0)) errors.push('safety.maxPoolAgeMinutes must be > 0');
  return errors;
}
