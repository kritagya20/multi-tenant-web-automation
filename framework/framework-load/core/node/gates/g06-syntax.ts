// G6: plain .js/.mjs files parse (TypeScript files are covered by the type check G14).

import { spawnSync } from 'node:child_process';
import { rel } from '../infra/file-walk.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';
import { gateSourceFiles } from './gate-source-files.ts';

// Runs `node --check` on every .js/.mjs file.
export function checkJsSyntax(adapter: NodeAdapter): GateResult[] {
  const files = gateSourceFiles(adapter).filter((f) => /\.(mjs|js)$/.test(f));
  const broken = files.filter((f) => spawnSync(process.execPath, ['--check', f]).status !== 0).map(rel);
  if (broken.length) return [gateResult('G6', 'FAIL', `syntax errors: ${broken.join(', ')}`)];
  return [gateResult('G6', 'PASS', `${files.length} .js/.mjs files parse`)];
}
