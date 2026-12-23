// G10: coding standards (CONTRIBUTING.md sections 11 to 13). FAIL lines stop the run; WARN lines stay visible.

import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { checkStandards } from '../standards/run-standards.ts';
import type { RuleResult } from '../standards/source-scan.ts';
import { gateResult } from './gate-types.ts';

// Formats a standards rule with its file:line hits for the gate message.
function formatRule(r: RuleResult): string {
  const hits = r.hits
    .slice(0, 25)
    .map((h) => `        - ${h}`)
    .join('\n');
  return `${r.id} ${r.msg}\n${hits}`;
}

// Runs every coding rule and folds the results into one gate line.
export function checkStandardsGate(adapter: NodeAdapter): GateResult[] {
  const all = checkStandards(adapter);
  const failed = all.filter((r) => r.level === 'FAIL');
  const warned = all.filter((r) => r.level === 'WARN');
  if (failed.length)
    return [gateResult('G10', 'FAIL', `standards: ${failed.length} rule(s) failed\n      ${failed.map(formatRule).join('\n      ')}`)];
  if (warned.length) {
    return [
      gateResult(
        'G10',
        'WARN',
        `standards: ${all.length - warned.length} pass, ${warned.length} warn\n      ${warned.map(formatRule).join('\n      ')}`
      ),
    ];
  }
  return [gateResult('G10', 'PASS', `standards: ${all.length} rules pass`)];
}
