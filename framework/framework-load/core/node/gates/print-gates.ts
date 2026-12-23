// Prints gate results for a person.

import type { GateResult } from '../record/run-record.ts';

// Prints the gate results and returns true when none failed.
export function printGates(results: GateResult[]): boolean {
  console.log('');
  for (const r of results) console.log(`  [${r.level}] ${r.id} ${r.msg}`);
  const failed = results.filter((r) => r.level === 'FAIL').length;
  console.log(`\nGates: ${failed ? 'FAIL' : 'PASS'} (${results.length} checks, ${failed} failed)\n`);
  return failed === 0;
}
