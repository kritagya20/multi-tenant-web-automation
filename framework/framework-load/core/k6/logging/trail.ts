// What one iteration did, step by step, so a failure can say where things started to drift. Kept per VU and reset by every iteration.
// Calls, checks and business events are recorded here by the framework; flow code does not write to it.

import { describeWhere, setWhere } from './log.ts';

type Scalar = string | number | boolean | null | undefined;

interface TrailEntry {
  /** Position in the iteration (1 = first). */
  n: number;
  text: string;
  ok: boolean;
}

/** What a failed call looked like, for the drift line. */
export interface CallFailure {
  method: string;
  path: string;
  expected: number[];
  cid: string;
  rid: string;
  message: string;
}

const MAX_ENTRIES = 40;
const EVENT_FIELDS = 5;
const EVENT_VALUE_CHARS = 40;
const SKIPPED_EVENT_FIELDS = ['request_id', 'entity_type'];

const trail = {
  startedMs: 0,
  total: 0,
  dropped: 0,
  entries: [] as TrailEntry[],
  firstBad: null as TrailEntry | null,
  firstBadDetail: '',
  context: {} as Record<string, Scalar>,
};

// Adds one entry; the oldest entries are dropped after MAX_ENTRIES, the first bad one is always kept.
function push(text: string, ok: boolean, detail: string): void {
  trail.total += 1;
  const entry: TrailEntry = { n: trail.total, text: `${trail.total} ${text}`, ok };
  if (!ok && !trail.firstBad) {
    trail.firstBad = entry;
    trail.firstBadDetail = detail;
  }
  trail.entries.push(entry);
  if (trail.entries.length > MAX_ENTRIES) {
    trail.entries.shift();
    trail.dropped += 1;
  }
}

/** Starts a new iteration: forgets the previous one. */
export function beginTrail(): void {
  trail.startedMs = Date.now();
  trail.total = 0;
  trail.dropped = 0;
  trail.entries.length = 0;
  trail.firstBad = null;
  trail.firstBadDetail = '';
  trail.context = {};
  setWhere('');
}

/** Milliseconds since the iteration started. */
export function iterationMs(): number {
  return Date.now() - trail.startedMs;
}

/** Records one HTTP call. `failure` is given only for an unexpected response. */
export function recordCall(call: {
  step: string;
  status: number;
  ms: number;
  id?: number;
  context: Record<string, Scalar>;
  where: string;
  failure?: CallFailure;
}): void {
  trail.context = call.context;
  setWhere(call.where || describeWhere(call.context));
  const id = call.id === undefined ? '' : ` id=${call.id}`;
  const failure = call.failure;
  const detail = failure
    ? `step ${call.step} ${failure.method} ${failure.path} answered ${call.status}, expected ${failure.expected.join('/')} (cid=${failure.cid} rid=${failure.rid}): ${failure.message}`
    : '';
  push(`${call.step} ${call.status}${id} ${call.ms}ms`, !failure, detail);
}

/** Records one labelled check and what it saw. */
export function recordCheck(label: string, ok: boolean, observed: string): void {
  push(ok ? `check "${label}" ok` : `check "${label}" FAILED observed=${observed}`, ok, `check "${label}" failed, observed ${observed}`);
}

/** Records one business event with its first few scalar fields (ids, amounts, outcomes). */
export function recordEvent(eventType: string, fields: Record<string, Scalar | Scalar[]>): void {
  const parts: string[] = [];
  for (const key of Object.keys(fields)) {
    const value = fields[key];
    if (SKIPPED_EVENT_FIELDS.includes(key) || value === undefined || value === null || Array.isArray(value)) continue;
    parts.push(`${key}=${String(value).slice(0, EVENT_VALUE_CHARS)}`);
    if (parts.length >= EVENT_FIELDS) break;
  }
  push(`event ${eventType}${parts.length ? ` ${parts.join(' ')}` : ''}`, true, '');
}

/** The safe dimensions of the session of the last call (for example partition and device), for failure events. */
export function trailContext(): Record<string, Scalar> {
  return trail.context;
}

/** What the failure report prints: where the drift began and the steps that led to it. */
export function describeTrail(crashed = false): { header: string; drift: string; steps: string } {
  const bad = trail.firstBad;
  const header = `${trail.total} step(s) in ${iterationMs()}ms`;
  let drift: string;
  if (bad) {
    const before = bad.n === 1 ? 'nothing succeeded before it' : `the ${bad.n - 1} step(s) before it were fine`;
    drift = `first drift at step ${bad.n}: ${trail.firstBadDetail}; ${before}`;
  } else if (crashed) {
    drift = `the flow code threw after step ${trail.total}; every call and check before it was as expected`;
  } else {
    drift = `no unexpected response and no failed check; the flow stopped on its own logic after ${trail.total} step(s)`;
  }
  const steps = trail.entries.map((entry) => (entry === bad ? `${entry.text} <-- first drift` : entry.text)).join(' | ');
  return { header, drift, steps: trail.dropped ? `(${trail.dropped} earlier step(s) not shown) ${steps}` : steps };
}
