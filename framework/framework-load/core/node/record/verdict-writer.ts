// Adds the PASS/FAIL/INVALID verdict and exit code to a run record.

import { computeVerdict, VERDICT_EXIT } from '../../common/verdict/compute-verdict.ts';
import type { Ctx } from '../project/adapter-contract.ts';
import type { RunRecord } from './run-record.ts';

// Adds the PASS/FAIL/INVALID verdict and exit code to a run record from its facts.
export function finalizeVerdict(ctx: Ctx, rec: Omit<RunRecord, 'verdict'>, reconcileRequired: boolean): RunRecord {
  const t = ctx.profile.thresholds;
  const v = computeVerdict({
    gatesOk: !rec.gates.some((g) => g.level === 'FAIL'),
    preflightOk: rec.preflight.ok,
    dataOk: rec.data.ok,
    cleanupOk: rec.cleanup ? rec.cleanup.ok : undefined,
    k6Ran: rec.load.ran,
    k6ExitCode: rec.load.k6ExitCode,
    requestsSent: rec.load.httpRequests || 0,
    counters: rec.load.counters,
    abortMetrics: ctx.adapter.definition.abortMetrics,
    failedThresholds: rec.load.failedThresholds,
    droppedIterations: rec.load.droppedIterations,
    maxDroppedIterations: t.maxDroppedIterations ?? 0,
    generatorCpuP90: rec.generator.cpuP90,
    generatorCpuMaxPercent: t.generatorCpuMaxPercent ?? 80,
    reconcile: rec.correctness.status,
    reconcileRequired,
    reportingOk:
      rec.schemaVersion === 1 ||
      (rec.telemetry?.status === 'PASS' && rec.reporting?.status !== 'ERROR' && rec.reporting?.status !== 'INCOMPLETE'),
  });
  return { ...rec, verdict: { ...v, exitCode: VERDICT_EXIT[v.verdict] } };
}
