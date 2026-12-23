// The failure report of one iteration: a FAIL block in the log (reason, where the drift began, the steps) and one structured event
// for the run report. Printed for every failure in steps mode, and for the first few per VU in quiet mode.

import { emitBusinessEvent } from '../reporting/telemetry.ts';
import { DEFAULT_DETAIL_LIMIT, log, STEPS_LOGGED } from './log.ts';
import { describeTrail, trailContext } from './trail.ts';

/** The event type the run report shows for a failed iteration. */
const FAILURE_EVENT = 'flow_failure_trail';

let detailLimit = DEFAULT_DETAIL_LIMIT;
let reported = 0;
let capNoticePrinted = false;

/** Sets how many failed iterations each VU details in quiet mode (profile http.logUnexpectedPerVu); the run init calls it. */
export function setFailureDetailLimit(limit: number): void {
  detailLimit = limit;
}

/** Reports a failed iteration; `error` is the message of a crash, when the flow threw. */
export function reportFailure(flow: string, reason: string, error?: string): void {
  if (!STEPS_LOGGED && reported >= detailLimit) {
    if (!capNoticePrinted) {
      capNoticePrinted = true;
      log.warn(`more failures on this VU are not detailed (limit ${detailLimit}, logUnexpectedPerVu); flow_failure still counts every one`);
    }
    return;
  }
  reported += 1;
  const found = describeTrail(Boolean(error));
  const details: Record<string, string> = { drift: found.drift, trail: found.steps };
  if (error) details.error = error;
  log.fail(`reason=${reason}  ${found.header}`, details);
  emitBusinessEvent(FAILURE_EVENT, { ...trailContext(), flow, reason, drift: found.drift, trail: found.steps });
}
