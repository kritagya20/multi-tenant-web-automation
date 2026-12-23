// Reads what the k6 logger wrote to k6.log (core/k6/logging/log.ts): the unexpected-response samples and the failed-iteration blocks.

import fs from 'node:fs';
import type { RunRecord } from './run-record.ts';

/** `HH:MM:SS.mmm  WARN   <flow>  <where>  unexpected response  step=.. METHOD /path status=N expected=.. cid=.. rid=.. :: message` */
const UNEXPECTED =
  /^\d{2}:\d{2}:\d{2}\.\d{3}\s+WARN\s+(\S+)\s+(\S+)\s+unexpected response\s+step=(\S+) (\S+) (\S+) status=(\d+) expected=(\S+) cid=(\S+) rid=(\S+) :: (.*)$/;
const FAIL_HEAD = /^\d{2}:\d{2}:\d{2}\.\d{3}\s+FAIL\s/;
const DETAIL_LINE = /^ {8}\S/;

// The log line as the logger wrote it, even when k6 ran without --log-format raw (time=.. level=.. msg="..").
function plain(line: string): string {
  return line
    .replace(/^time="[^"]*" level=\S+ msg="/, '')
    .replace(/" source=console$/, '')
    .replace(/\\"/g, '"');
}

// The lines of a log file, or none when it does not exist.
function linesOf(logFile: string): string[] {
  return fs.existsSync(logFile) ? fs.readFileSync(logFile, 'utf8').split(/\r?\n/).map(plain) : [];
}

/** The unexpected-response lines of k6.log (capped per VU by the logger), up to `limit`. */
export function failuresFromLog(logFile: string, limit = 200): RunRecord['failures'] {
  const out: RunRecord['failures'] = [];
  for (const line of linesOf(logFile)) {
    const m = UNEXPECTED.exec(line);
    if (!m) continue;
    out.push({
      flow: m[1]!,
      step: m[3]!,
      method: m[4]!,
      path: m[5]!,
      status: Number(m[6]),
      cid: m[8]!,
      rid: m[9] || '-',
      message: m[10]!,
    });
    if (out.length >= limit) break;
  }
  return out;
}

/** The first failed iterations as printable blocks: the FAIL line and its indented drift and trail lines. */
export function failureBlocksFromLog(logFile: string, limit = 3): string[] {
  const blocks: string[] = [];
  let current: string[] | null = null;
  for (const line of linesOf(logFile)) {
    if (FAIL_HEAD.test(line)) {
      if (blocks.length + (current ? 1 : 0) >= limit) break;
      if (current) blocks.push(current.join('\n'));
      current = [line];
    } else if (current && DETAIL_LINE.test(line)) current.push(line);
    else if (current) {
      blocks.push(current.join('\n'));
      current = null;
    }
  }
  if (current && blocks.length < limit) blocks.push(current.join('\n'));
  return blocks;
}
