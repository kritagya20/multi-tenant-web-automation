// G18: the Java exports the project is bound to exist, are newer than the Java sources and SQL they come from, and every
// step of the project resolves against the Java endpoint catalog.

import { resolveSteps } from '../../common/bridge/load-endpoint-catalog.ts';
import { type ContractFiles, exportCommand, newestJavaSource, readAllExportedConfigs, readContracts } from '../infra/java-exports-files.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';

// Checks the exports of the project's tenant/app.
export function checkJavaExports(adapter: NodeAdapter): GateResult[] {
  const binding = adapter.definition.javaExports;
  const out: GateResult[] = [];
  let contracts: ContractFiles;
  try {
    contracts = readContracts(binding);
  } catch (e) {
    return [gateResult('G18', 'FAIL', (e as Error).message)];
  }
  const newestSource = newestJavaSource(binding);
  const stale = [
    ['endpoints.json', contracts.endpoints.generatedAt],
    ['queries.json', contracts.queries.generatedAt],
    ...readAllExportedConfigs(binding).map((c) => [`config.json (${c.run.env})`, c.generatedAt]),
  ].filter(([, at]) => Date.parse(at as string) < newestSource);
  if (stale.length)
    out.push(
      gateResult('G18', 'FAIL', `exports older than the Java sources: ${stale.map(([n]) => n).join(', ')}. Run: ${exportCommand(binding)}`)
    );
  const { endpoints, problems } = resolveSteps(adapter.definition.steps, contracts.endpoints, binding);
  if (problems.length)
    out.push(gateResult('G18', 'FAIL', `steps that do not resolve against the Java catalog:\n      - ${bullets(problems)}`));
  else out.push(gateResult('G18', 'PASS', `${Object.keys(endpoints).length} steps resolve against the Java endpoint catalog`));
  return out;
}
