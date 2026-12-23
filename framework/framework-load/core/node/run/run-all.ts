// The whole run, step by step: gates, pre-run cleanup, data refill, preflight, k6, reconcile, then the run record and reports.
// The controller decides; k6 only generates load. A record is written even when an early step stops the run.

import type { Ctx } from '../project/adapter-contract.ts';
import type { RunRecord } from '../record/run-record.ts';
import { checkpoint, finishRun, newRunSession } from './run-session.ts';
import { cleanupStep } from './steps/cleanup-step.ts';
import { dataStep } from './steps/data-step.ts';
import { gatesStep } from './steps/gates-step.ts';
import { loadStep } from './steps/load-step.ts';
import { preflightStep } from './steps/preflight-step.ts';
import { reconcileStep } from './steps/reconcile-step.ts';
import { reportingStep } from './steps/reporting-step.ts';

// Runs every step in order, stopping (with a complete record) at the first one that cannot continue.
export async function runAll(ctx: Ctx): Promise<RunRecord> {
  const s = newRunSession(ctx);
  if (!gatesStep(s)) return finishRun(s);
  checkpoint(s, 'gates');
  if (!(await cleanupStep(s))) return finishRun(s);
  checkpoint(s, 'cleanup');
  if (!(await dataStep(s))) return finishRun(s);
  checkpoint(s, 'data');
  if (!(await preflightStep(s))) return finishRun(s);
  checkpoint(s, 'preflight');
  await loadStep(s);
  checkpoint(s, 'k6');
  await reconcileStep(s);
  await reportingStep(s);
  checkpoint(s, 'reporting');
  return finishRun(s);
}
