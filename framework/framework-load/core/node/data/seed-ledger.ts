// Append-only ledger of every seed event (requested, done, failed, verified).

import fs from 'node:fs';
import path from 'node:path';
import type { Ctx } from '../project/adapter-contract.ts';

// Path of the append-only seed ledger for the current environment.
const ledgerFile = (ctx: Ctx) => path.join(ctx.adapter.dir, 'data', 'ledger', `${ctx.envName}.ndjson`);

// Appends one JSON event line to the ledger (requested, done, failed, verified ...).
export function appendLedger(ctx: Ctx, event: Record<string, unknown>): void {
  const file = ledgerFile(ctx);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.appendFileSync(
    file,
    `${JSON.stringify({ ts: new Date().toISOString(), env: ctx.envName, project: ctx.adapter.definition.id, ...event })}\n`
  );
}

// Reads every ledger event of the current environment.
export function readLedger(ctx: Ctx): Record<string, any>[] {
  const file = ledgerFile(ctx);
  if (!fs.existsSync(file)) return [];
  return fs
    .readFileSync(file, 'utf8')
    .split('\n')
    .filter(Boolean)
    .map((l) => JSON.parse(l));
}

// Sums the units seeded today (UTC day) from the ledger, for the daily cap.
export function unitsSeededToday(ctx: Ctx): number {
  const day = new Date().toISOString().slice(0, 10);
  return readLedger(ctx)
    .filter((e) => e.event === 'seed_done' && String(e.ts).slice(0, 10) === day)
    .reduce((a, e) => a + Number(e.seededUnits || 0), 0);
}
