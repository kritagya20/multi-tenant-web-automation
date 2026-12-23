// perf standards: runs only the coding-standard rules and prints every result.

import type { Ctx } from '../../project/adapter-contract.ts';
import { checkStandards } from '../../standards/run-standards.ts';

// Prints PASS/WARN/FAIL per rule with file:line hits; exit 1 when a rule failed.
export function standardsCommand(ctx: Ctx): number {
  const results = checkStandards(ctx.adapter);
  for (const r of results) {
    console.log(`  [${r.level}] ${r.id} ${r.msg}`);
    for (const h of r.hits.slice(0, 25)) console.log(`        - ${h}`);
  }
  const failed = results.filter((r) => r.level === 'FAIL').length;
  console.log(`\nstandards: ${results.length - failed} pass/warn, ${failed} fail`);
  return failed ? 1 : 0;
}
