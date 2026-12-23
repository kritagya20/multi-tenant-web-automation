// Shapes shared by the gate files: the options of a gates run and a one-line result builder.

import type { GateResult } from '../record/run-record.ts';

export interface GateOptions {
  envName: string;
  /** The profile the run uses (G8 checks the fixtures against it; G1 and G2 check every profile). */
  profileName: string;
  levelName?: string;
  /** Skip the slow gates (type check, tests) - only for commands that already ran them. */
  fast?: boolean;
}

// Builds one gate result line.
export function gateResult(id: string, level: GateResult['level'], msg: string): GateResult {
  return { id, level, msg };
}

// Indents a list of lines under a gate message.
export function bullets(lines: string[]): string {
  return lines.join('\n      - ');
}
