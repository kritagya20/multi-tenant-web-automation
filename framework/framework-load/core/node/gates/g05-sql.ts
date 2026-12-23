// G5: every SQL file of the app module (src/test/resources/queries, shared with the Java tests) is one read-only
// SELECT/WITH statement, and the Node binder and the Java binder (queries.json) read the same :name parameters in it.

import fs from 'node:fs';
import path from 'node:path';
import { compareQueryParameters } from '../../common/bridge/load-query-catalog.ts';
import { rel, walk } from '../infra/file-walk.ts';
import { appQueriesDir, readContracts } from '../infra/java-exports-files.ts';
import { assertReadOnlySql, sqlParameterNames } from '../infra/read-only-database.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';

// Runs the read-only guard over every .sql file and compares its parameters with the Java binder's.
export function checkSqlReadOnly(adapter: NodeAdapter): GateResult[] {
  const binding = adapter.definition.javaExports;
  const folder = appQueriesDir(binding);
  const files = walk(folder, (n) => n.endsWith('.sql'));
  const bad: string[] = [];
  const nodeNames: Record<string, string[]> = {};
  for (const f of files) {
    const sql = fs.readFileSync(f, 'utf8');
    try {
      assertReadOnlySql(sql, rel(f));
    } catch (e) {
      bad.push((e as Error).message);
    }
    nodeNames[path.relative(folder, f).split(path.sep).join('/')] = sqlParameterNames(sql);
  }
  const out: GateResult[] = [];
  if (bad.length) out.push(gateResult('G5', 'FAIL', `non read-only SQL:\n      - ${bullets(bad)}`));
  else out.push(gateResult('G5', 'PASS', `${files.length} SQL files are single read-only SELECT/WITH statements`));
  try {
    const differences = compareQueryParameters(nodeNames, readContracts(binding).queries);
    if (differences.length)
      out.push(gateResult('G5', 'FAIL', `Node and Java read the SQL parameters differently:\n      - ${bullets(differences)}`));
    else out.push(gateResult('G5', 'PASS', `Node and Java bind the same :name parameters in all ${files.length} SQL files`));
  } catch (e) {
    out.push(gateResult('G5', 'FAIL', (e as Error).message));
  }
  return out;
}
