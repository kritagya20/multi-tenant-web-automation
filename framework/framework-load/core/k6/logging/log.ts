// The k6 logger: one entry point, one line shape, the same level names as the UI framework (info, warn, error, pass, fail, debug).
// A line is "<time>  <LEVEL>  <flow>  <where>  <message>", optionally followed by indented detail lines. k6 runs with
// --log-format raw, so these lines reach the screen and k6.log exactly as written. Every message is redacted before it is printed.

import exec from 'k6/execution';
import { redactTelemetryText } from '../../common/safety/telemetry-privacy.ts';

/** steps: every call and check is logged (smoke levels). quiet: only run milestones, warnings, errors, failures and progress (load levels). */
export type LogMode = 'steps' | 'quiet';

const MODE: LogMode = __ENV.LOG_MODE === 'quiet' ? 'quiet' : 'steps';
const DEBUG = __ENV.LOG_DEBUG === '1' || __ENV.LOG_DEBUG === 'true';
const PROGRESS_MS = (Number(__ENV.LOG_PROGRESS_SECONDS) > 0 ? Number(__ENV.LOG_PROGRESS_SECONDS) : 30) * 1000;
const FLOW_WIDTH = 22;
const WHERE_WIDTH = 14;
const DETAIL_INDENT = '        ';

/** True when every call and check is logged; hot paths test it before building a message. */
export const STEPS_LOGGED: boolean = MODE === 'steps';

/** How many unexpected responses and failed iterations each VU details in quiet mode, unless the profile sets http.logUnexpectedPerVu. */
export const DEFAULT_DETAIL_LIMIT = 5;

const scope = { flow: 'none', where: '-' };
let lastProgressMs = 0;

// Two-digit number with a leading zero.
function two(value: number): string {
  return value < 10 ? `0${value}` : String(value);
}

// The current time as HH:MM:SS.mmm.
function stamp(): string {
  const now = new Date();
  const ms = now.getMilliseconds();
  return `${two(now.getHours())}:${two(now.getMinutes())}:${two(now.getSeconds())}.${ms < 10 ? '00' : ms < 100 ? '0' : ''}${ms}`;
}

// Removes credentials and identity-shaped text from a message.
function clean(text: string): string {
  return redactTelemetryText('error_message', text);
}

// Builds one log entry: the head line and an indented line per detail.
function format(level: string, message: string, details?: Record<string, string>): string {
  const head = `${stamp()}  ${level.padEnd(5)}  ${currentFlow().padEnd(FLOW_WIDTH)}  ${scope.where.padEnd(WHERE_WIDTH)}  ${clean(message)}`;
  if (!details) return head;
  return (
    head +
    Object.keys(details)
      .map((key) => `\n${DETAIL_INDENT}${key.padEnd(7)}${clean(String(details[key]))}`)
      .join('')
  );
}

// "checkoutHappyPath" -> "CHECKOUT HAPPY PATH".
function humanize(name: string): string {
  return name.replace(/([a-z0-9])([A-Z])/g, '$1 $2').toUpperCase();
}

/** Remembers which flow is running, so every line, failure and hook can name it. */
export function setFlow(name: string): void {
  scope.flow = name;
}

/** The name of the flow that is running. */
export function currentFlow(): string {
  return scope.flow;
}

/** Where the next lines come from: a short label of the session that made the last call (for example "s9001/t1"); empty means unknown. */
export function setWhere(where: string): void {
  scope.where = where || '-';
}

/** The label built from the safe dimensions of a session (partition, device, ...) when the app gives no short label. */
export function describeWhere(context: Record<string, string | number | boolean | null | undefined>): string {
  return Object.keys(context)
    .map((key) => context[key])
    .filter((value) => value !== undefined && value !== null && value !== '')
    .join('/');
}

export const log = {
  /** One line per call or step. Steps mode only. */
  info(message: string): void {
    if (STEPS_LOGGED) console.log(format('INFO', message));
  },
  /** A check or a flow that went as expected. Steps mode only. */
  pass(message: string): void {
    if (STEPS_LOGGED) console.log(format('PASS', message));
  },
  /** Something unexpected that did not stop the run. Always printed. */
  warn(message: string, details?: Record<string, string>): void {
    console.warn(format('WARN', message, details));
  },
  /** A problem that stops a unit of work (a crash, an unusable response). Always printed. */
  error(message: string, details?: Record<string, string>): void {
    console.error(format('ERROR', message, details));
  },
  /** A flow or check that failed, with the details that locate the drift. Always printed. */
  fail(message: string, details?: Record<string, string>): void {
    console.error(format('FAIL', message, details));
  },
  /** Extra detail for troubleshooting. Printed only with LOG_DEBUG=1. */
  debug(message: string): void {
    if (DEBUG) console.log(format('DEBUG', message));
  },
  /** A fact about the run itself (setup, plan, teardown, tool results). Always printed. */
  milestone(message: string): void {
    console.log(format('RUN', message));
  },
  /** The start of one flow iteration, in the style of the UI flow banner. Steps mode only. */
  flow(name: string): void {
    if (STEPS_LOGGED) console.log(format('FLOW', humanize(name)));
  },
};

/** In quiet mode, one progress line every LOG_PROGRESS_SECONDS (default 30), written by the first VU: elapsed time, iterations and active VUs of the whole test. */
export function logProgress(): void {
  if (STEPS_LOGGED || exec.vu.idInTest !== 1) return;
  const now = Date.now();
  if (lastProgressMs === 0) lastProgressMs = now;
  if (now - lastProgressMs < PROGRESS_MS) return;
  lastProgressMs = now;
  const seconds = Math.round(exec.instance.currentTestRunDuration / 1000);
  log.milestone(
    `progress  elapsed ${Math.floor(seconds / 60)}m${two(seconds % 60)}s  iterations ${exec.instance.iterationsCompleted}  active VUs ${exec.instance.vusActive}`
  );
}
