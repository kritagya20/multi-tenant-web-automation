// Merges a level over the profile defaults (one level deep).
import { isPlainObject } from '../units/objects.ts';
import type { Level, Profile } from '../contracts/profile.ts';

/** Level values override defaults; nested objects are merged one level deep. */
export function resolveLevel(profile: Profile, levelName: string): Level {
  const level = profile.levels && profile.levels[levelName];
  if (!level) {
    throw new Error(`Unknown level "${levelName}". Known levels: ${Object.keys(profile.levels || {}).join(', ')}`);
  }
  const merged: Record<string, unknown> = { name: levelName };
  const defaults = profile.defaults || {};
  for (const key of new Set([...Object.keys(defaults), ...Object.keys(level)])) {
    const d = defaults[key];
    const l = level[key];
    merged[key] = isPlainObject(d) && isPlainObject(l) ? { ...d, ...l } : l !== undefined ? l : d;
  }
  return merged as unknown as Level;
}
