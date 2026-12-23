// Runs one k6 tool script before or after a run and reads what it reported: its exit code, the JSON summary it printed after a
// marker, and the detail lines worth showing. The app decides which tool, which marker and what the numbers mean.

import fs from 'node:fs';
import type { Ctx } from '../project/adapter-contract.ts';
import { runK6 } from './k6-process.ts';

export interface ToolRun<S> {
  exitCode: number;
  /** The JSON printed after the last line containing the marker, or null when the tool never printed one. */
  summary: S | null;
  /** Lines of the tool's log that match `detail`. */
  lines: string[];
}

// The JSON after the last marker line of a log, or null when there is none or it is not valid.
function readSummary<S>(log: string, marker: string): S | null {
  const line = log
    .split(/\r?\n/)
    .reverse()
    .find((candidate) => candidate.includes(marker));
  if (!line) return null;
  try {
    return JSON.parse(line.slice(line.indexOf(marker) + marker.length)) as S;
  } catch {
    return null;
  }
}

/** Runs a tool script quietly with the given environment, writes its log to `logFile` and reads the summary and detail lines. */
export async function runToolWithSummary<S>(
  ctx: Ctx,
  tool: { script: string; env: Record<string, string>; logFile: string; marker: string; detail: RegExp }
): Promise<ToolRun<S>> {
  const result = await runK6(ctx, tool.script, tool.env, tool.logFile, ['--quiet', '--summary-mode', 'disabled']);
  const log = fs.existsSync(tool.logFile) ? fs.readFileSync(tool.logFile, 'utf8') : '';
  return {
    exitCode: result.exitCode,
    summary: readSummary<S>(log, tool.marker),
    lines: log.split(/\r?\n/).filter((line) => tool.detail.test(line)),
  };
}
