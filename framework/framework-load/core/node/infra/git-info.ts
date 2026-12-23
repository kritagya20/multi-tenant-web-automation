// Current git commit, branch and dirty flag for run metadata.

import { spawnSync } from 'node:child_process';
import { ROOT } from './repo-root.ts';

// Returns the current git commit, branch and whether there are uncommitted changes.
export function gitInfo(): { sha: string | null; dirty: boolean | null; branch: string | null } {
  // Runs one git command and returns its trimmed output, or null on failure.
  const run = (a: string[]) => {
    const r = spawnSync('git', a, { cwd: ROOT, encoding: 'utf8' });
    return r.status === 0 ? r.stdout.trim() : null;
  };
  const sha = run(['rev-parse', 'HEAD']);
  const status = run(['status', '--porcelain']);
  return { sha, dirty: status === null ? null : status.length > 0, branch: run(['rev-parse', '--abbrev-ref', 'HEAD']) };
}
