// Run verdict: PASS / FAIL / INVALID from the facts of one run. PURE (S3).
//   INVALID: the test itself is broken, so its numbers say nothing about the system (never report as slow/fast).
//   FAIL:    the test was valid and the system missed a criterion (SLO, correctness).
//   PASS:    valid and every criterion met.

export type Verdict = 'PASS' | 'FAIL' | 'INVALID';

export interface VerdictInput {
  gatesOk: boolean;
  preflightOk: boolean;
  dataOk: boolean;
  /** false when the project's pre-run cleanup failed (leftovers may distort the run). Absent = no cleanup. */
  cleanupOk?: boolean;
  k6Ran: boolean;
  k6ExitCode: number | null;
  /** HTTP requests k6 sent (http_reqs); 0 with a clean exit means the plan sent nothing, so nothing was measured. */
  requestsSent: number;
  /** counter name -> count, for abort metrics and pool_exhausted */
  counters: Record<string, number>;
  abortMetrics: { name: string; meaning: 'invalid' | 'defect' }[];
  /** thresholds that failed: "metric: expression" */
  failedThresholds: string[];
  droppedIterations: number;
  maxDroppedIterations: number;
  generatorCpuP90: number | null;
  generatorCpuMaxPercent: number;
  reconcile: 'PASS' | 'FAIL' | 'SKIPPED' | 'ERROR' | 'NOT_RUN';
  reconcileRequired: boolean;
  /** false when mandatory request/business reporting evidence is missing, corrupt or inconsistent. */
  reportingOk?: boolean;
}

export const VERDICT_EXIT: Record<Verdict, number> = { PASS: 0, FAIL: 1, INVALID: 3 };

// Turns the facts of a run into PASS, FAIL or INVALID with the reasons.
export function computeVerdict(v: VerdictInput): { verdict: Verdict; reasons: string[] } {
  const invalid: string[] = [];
  const fail: string[] = [];
  if (!v.gatesOk) invalid.push('gates failed: no load was sent');
  if (!v.preflightOk) invalid.push('preflight/pools failed: no load was sent');
  if (!v.dataOk) invalid.push('data provisioning failed or was not verified');
  const cleanupOk = v.cleanupOk !== false;
  if (!cleanupOk) invalid.push('pre-run cleanup failed: leftovers of earlier runs may remain, no load was sent');
  if (v.gatesOk && v.preflightOk && v.dataOk && cleanupOk) {
    if (v.reportingOk === false) invalid.push('detailed reporting failed or is incomplete');
    if (!v.k6Ran) invalid.push('k6 did not run');
    else if (v.k6ExitCode !== 0 && v.k6ExitCode !== 99)
      invalid.push(`k6 exited with ${v.k6ExitCode} (setup error, script error or abort) - see k6.log`);
    else if (v.requestsSent === 0) invalid.push('k6 sent no request: empty metrics pass every threshold, so nothing was measured');
    for (const m of v.abortMetrics) {
      const n = v.counters[m.name] || 0;
      if (n > 0) (m.meaning === 'defect' ? fail : invalid).push(`${m.name} = ${n}`);
    }
    if ((v.counters.pool_exhausted || 0) > 0)
      invalid.push(`pool_exhausted = ${v.counters.pool_exhausted}: the data pool was too small for the load`);
    if (v.droppedIterations > v.maxDroppedIterations) {
      invalid.push(
        `dropped_iterations = ${v.droppedIterations} > ${v.maxDroppedIterations}: the planned load was not delivered (raise VUs or check the generator)`
      );
    }
    if (v.generatorCpuP90 !== null && v.generatorCpuP90 > v.generatorCpuMaxPercent) {
      invalid.push(
        `load generator CPU p90 ${v.generatorCpuP90.toFixed(0)}% > ${v.generatorCpuMaxPercent}%: latencies are inflated by the generator`
      );
    }
    const abortNames = new Set([...v.abortMetrics.map((m) => m.name), 'pool_exhausted', 'dropped_iterations']);
    for (const t of v.failedThresholds) if (!abortNames.has(t.split(':')[0] || '')) fail.push(`threshold failed: ${t}`);
    if (v.reconcile === 'FAIL') fail.push('reconcile FAIL: the books are wrong after the run');
    if (v.reconcileRequired && (v.reconcile === 'ERROR' || v.reconcile === 'NOT_RUN'))
      invalid.push(`reconcile ${v.reconcile}: correctness was not checked`);
  }
  if (invalid.length) return { verdict: 'INVALID', reasons: [...invalid, ...fail] };
  if (fail.length) return { verdict: 'FAIL', reasons: fail };
  return { verdict: 'PASS', reasons: [] };
}
