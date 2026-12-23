// Reads a recorded run (<app module>/ExtentReports/<tenant>-<app>/load/<runId>/run.json).

import path from 'node:path';
import { readJsonFile } from '../infra/json-files.ts';
import type { Ctx } from '../project/adapter-contract.ts';
import type { RunRecord } from '../record/run-record.ts';
import { reportDirFor } from '../run/run-id.ts';

// Reads the run.json of a run id and returns it with its report folder.
export function loadRecord(ctx: Ctx, runId: string): { dir: string; rec: RunRecord } {
  const dir = reportDirFor(ctx, runId);
  return { dir, rec: readJsonFile<RunRecord>(path.join(dir, 'run.json')) };
}
