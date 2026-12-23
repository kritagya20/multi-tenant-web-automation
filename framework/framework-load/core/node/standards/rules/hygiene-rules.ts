// Rules S7-S10: hygiene (no TODO, no console.log in flows, no var or loose equality, file headers).

import fs from 'node:fs';
import { rel, walk } from '../../infra/file-walk.ts';
import { appQueriesDir } from '../../infra/java-exports-files.ts';
import { ruleResult } from '../standards-context.ts';
import type { StandardsContext } from '../standards-context.ts';
import { grep } from '../source-scan.ts';
import type { RuleResult } from '../source-scan.ts';

// Runs S7-S10 over the scanned files.
export function hygieneRules(c: StandardsContext): RuleResult[] {
  const sqlFiles = walk(appQueriesDir(c.def.javaExports), (n) => n.endsWith('.sql'));
  const missingHeader = c.everything.filter((f) => !/^\s*(\/\/|\/\*|#!)/.test(fs.readFileSync(f, 'utf8')));
  return [
    ruleResult('S7', 'no TODO/FIXME in code or SQL', [...grep(c.scanned, /\b(TODO|FIXME)\b/), ...grep(sqlFiles, /\b(TODO|FIXME)\b/)]),
    ruleResult(
      'S8',
      'no console.log in flows or request builders (failures are counted, not printed)',
      grep([...c.under(`${c.spec.flowsDir}/`), ...c.apiFiles], /console\.log\s*\(/, true)
    ),
    ruleResult('S9a', 'no var declarations', grep(c.scanned, /(^|[;{}\s])var\s+[A-Za-z_$]/, true)),
    ruleResult('S9b', 'strict equality only', grep(c.scanned, /[^=!<>]==[^=]|!=[^=]/, true)),
    ruleResult(
      'S10',
      'every source file starts with a header comment',
      missingHeader.map((f) => `${rel(f)}:1`)
    ),
  ];
}
