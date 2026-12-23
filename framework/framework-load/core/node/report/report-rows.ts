// Small helpers an app's report collector shares: cap the rows of a table, read typed fields of a business event, and build one
// row of the consistency table that compares two ways of counting the same thing.

import type { BusinessEvent } from '../record/telemetry-reader.ts';

/** Converts driver rows to plain objects and applies a row cap; an exceeded cap is added to `issues` so the report says so. */
export function capRows(rows: any[], limit: number, label: string, issues: string[]): Record<string, unknown>[] {
  if (rows.length > limit) issues.push(`${label} exceeded the ${limit} row reporting cap`);
  return rows.slice(0, limit).map((row) => ({ ...row }));
}

/** A number from an event field, or null when it is absent or not a number. */
export function eventNumber(event: BusinessEvent, key: string): number | null {
  const value = Number(event.fields[key]);
  return Number.isFinite(value) ? value : null;
}

/** An array from an event field, or an empty list when it is absent. */
export function eventArray(event: BusinessEvent, key: string): unknown[] {
  const value = event.fields[key];
  return Array.isArray(value) ? value : [];
}

/** One row of the consistency table: what k6 counted for a metric against what another source observed. */
export function consistencyRow(source: string, metric: string, k6Counter: number | undefined, observed: number): Record<string, unknown> {
  const counted = Number(k6Counter || 0);
  return { source, metric, k6_counter: counted, observed, matches: counted === observed };
}
