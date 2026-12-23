// perf sql: an ad-hoc READ-ONLY query against the project database (same guards as every other query).
//   perf sql "SELECT ... WHERE id = :id" --id 5      perf sql --file pools/x.sql --partitionId 2 (relative to the app module's queries folder)

import { str } from '../../infra/command-line-args.ts';
import { appQueriesDir } from '../../infra/java-exports-files.ts';
import { loadSql, openReadOnlyDb } from '../../infra/read-only-database.ts';
import type { Ctx } from '../../project/adapter-contract.ts';

const RESERVED_OPTIONS = new Set(['_', 'project', 'env', 'file', 'json', 'level', 'partitions']);

// Converts a CLI parameter to a number when it is all digits, else keeps the text.
const toParam = (v: string) => (/^\d+$/.test(v) ? Number(v) : v);

// Every other --name value becomes a named SQL parameter ("a,b" becomes a list).
function sqlParams(args: Ctx['args']): Record<string, unknown> {
  return Object.fromEntries(
    Object.entries(args)
      .filter(([k]) => !RESERVED_OPTIONS.has(k))
      .map(([k, v]) => [k, String(v).includes(',') ? String(v).split(',').map(toParam) : toParam(String(v))])
  );
}

// Runs the query and prints the rows.
export async function sqlCommand(ctx: Ctx): Promise<number> {
  const file = str(ctx.args.file);
  const queries = appQueriesDir(ctx.adapter.definition.javaExports);
  const text = file ? loadSql(queries, file) : ctx.args._.slice(1).join(' ');
  if (!text.trim()) throw new Error('usage: perf sql "<SELECT ...>" [--param value]  |  perf sql --file <path.sql>');
  const db = await openReadOnlyDb(queries);
  try {
    const rows = await db.queryText(text, sqlParams(ctx.args), file || 'adhoc');
    if (ctx.args.json) console.log(JSON.stringify(rows, null, 2));
    else console.table(rows);
    console.log(`${rows.length} row(s)`);
  } finally {
    await db.close();
  }
  return 0;
}
