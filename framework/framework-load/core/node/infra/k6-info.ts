// Installed k6 version.

import { spawnSync } from 'node:child_process';

// Returns the installed k6 version number, or null when k6 is not on PATH.
export function k6Version(): string | null {
  const r = spawnSync('k6', ['version'], { encoding: 'utf8' });
  const m = /v(\d+\.\d+\.\d+)/.exec(r.stdout || '');
  return m ? (m[1] as string) : null;
}
