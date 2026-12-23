// G3: every environment's hosts are https (or localhost), on the allow-list, and do not look like production.
// The environments are the exported Java configs of the project's tenant/app (one per exported env).

import { resolveEnvironment } from '../../common/safety/environment-guard.ts';
import { environmentsFromJava, exportCommand, exportsDir } from '../infra/java-exports-files.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';

// Resolves every exported environment of the project through the host guard.
export function checkEnvironments(adapter: NodeAdapter): GateResult[] {
  const def = adapter.definition;
  const out: GateResult[] = [];
  let envs: { environments: Record<string, Record<string, unknown>>; denySubstrings: string[] };
  try {
    envs = environmentsFromJava(def.javaExports, def.services);
  } catch (e) {
    return [gateResult('G3', 'FAIL', (e as Error).message)];
  }
  if (!Object.keys(envs.environments).length)
    return [
      gateResult('G3', 'FAIL', `no Java config export found in ${exportsDir(def.javaExports)}. Run: ${exportCommand(def.javaExports)}`),
    ];
  for (const name of Object.keys(envs.environments)) {
    try {
      resolveEnvironment(envs, name, def.services);
      out.push(gateResult('G3', 'PASS', `environment "${name}" passes the host allow/deny rules`));
    } catch (e) {
      out.push(gateResult('G3', 'FAIL', `environment "${name}": ${(e as Error).message}`));
    }
  }
  return out;
}
