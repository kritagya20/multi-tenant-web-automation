// A labelled check: runs the k6 check, counts it, logs it and records it in the iteration trail, so a failed check is named in the failure report.

import { check } from 'k6';
import { log, STEPS_LOGGED } from '../logging/log.ts';
import { recordCheck } from '../logging/trail.ts';

// Short, single-line text of the value a check saw.
function describe(value: unknown): string {
  const text = typeof value === 'object' ? JSON.stringify(value) : String(value);
  return text && text.length > 120 ? `${text.slice(0, 120)}...` : String(text);
}

/** Checks a value against a predicate under a label (what must be true); returns the result. */
export function verify<T>(label: string, value: T, predicate: (value: T) => boolean): boolean {
  const ok = check(value, { [label]: predicate });
  recordCheck(label, ok, describe(value));
  if (!ok) log.warn(`check failed  "${label}"  observed ${describe(value)}`);
  else if (STEPS_LOGGED) log.pass(`check  "${label}"`);
  return ok;
}
