// The only sleep() in the codebase: think time between steps, taken from the level (standard S4).

import { sleep } from 'k6';
import { randomBetween } from '../../common/units/random.ts';
import type { Level } from '../../common/contracts/profile.ts';

// Pauses the robot for a random think time taken from the level's thinkTimeSeconds.
export function think(level: Pick<Level, 'thinkTimeSeconds'>): void {
  const t = level.thinkTimeSeconds;
  if (t.max > 0) sleep(randomBetween(t.min, t.max));
}
