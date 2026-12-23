// G14: the whole repository type-checks in strict mode (type stripping alone never checks types).

import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { ROOT } from '../infra/repo-root.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';

// Runs `tsc --noEmit` with the repo's tsconfig and reports the first errors.
export function checkTypes(): GateResult[] {
  const tsc = spawnSync(
    process.execPath,
    [path.join(ROOT, 'node_modules', 'typescript', 'bin', 'tsc'), '--noEmit', '-p', path.join(ROOT, 'tsconfig.json')],
    {
      encoding: 'utf8',
    }
  );
  if (tsc.status === 0) return [gateResult('G14', 'PASS', 'tsc --noEmit (strict) clean')];
  const lines = (tsc.stdout || tsc.stderr || '').trim().split('\n').slice(0, 20).join('\n      ');
  return [gateResult('G14', 'FAIL', `type errors:\n      ${lines}`)];
}
