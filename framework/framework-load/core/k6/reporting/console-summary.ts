// End-of-test console summary from k6 summary data. No remote imports (S5). The full data is also written as
// summary.json by the project's handleSummary; the Node run record is built from that file, not from this text.

interface MetricData {
  values: Record<string, number>;
  thresholds?: Record<string, { ok: boolean }>;
}

// Formats milliseconds for the summary table ('-' when missing).
const fmtMs = (v: number | undefined) => (v === undefined || v === null ? '-' : `${Math.round(v)}ms`);

// Returns 'ok' or 'FAIL' for a metric depending on whether its pass marks held.
function thresholdState(metric: MetricData | undefined): string {
  if (!metric || !metric.thresholds) return '';
  return Object.values(metric.thresholds).some((th) => th.ok === false) ? '  FAIL' : '  ok';
}

// Builds the end-of-run console summary: counters, rates, per-step latency and extra trends.
export function textSummary(
  data: { metrics?: Record<string, MetricData> },
  meta: { title: string; runId: string; env: string; level: string },
  counters: string[],
  trends: { name: string; label: string }[] = []
): string {
  const m = data.metrics || {};
  const lines: string[] = ['', `==== ${meta.title} run ${meta.runId} | env=${meta.env} level=${meta.level} ====`];
  for (const name of [...counters, 'dropped_iterations']) {
    const x = m[name];
    if (x) lines.push(`${name.padEnd(28)} ${String(x.values.count).padStart(8)}${thresholdState(x)}`);
  }
  for (const name of ['flow_success', 'unexpected_response', 'checks', 'http_req_failed']) {
    const x = m[name];
    if (!x || x.values.rate === undefined) continue;
    // A rate with no samples (e.g. no check() ran) is not 0%: say so instead of printing a vacuous "0.00% ok"
    if (x.values.passes === 0 && x.values.fails === 0) lines.push(`${name.padEnd(28)} ${'n/a'.padStart(8)}  (no samples)`);
    else lines.push(`${name.padEnd(28)} ${(x.values.rate * 100).toFixed(2).padStart(7)}%${thresholdState(x)}`);
  }
  lines.push('', `${'step latency'.padEnd(44)} ${'p50'.padStart(8)} ${'p95'.padStart(8)} ${'p99'.padStart(8)} ${'max'.padStart(8)}`);
  for (const [key, metric] of Object.entries(m)) {
    if (!key.startsWith('http_req_duration{step:')) continue;
    const v = metric.values;
    if (!v || v.count === 0 || v['p(95)'] === undefined) continue;
    lines.push(
      `${key.replace('http_req_duration', '').padEnd(44)} ${fmtMs(v.med).padStart(8)} ${fmtMs(v['p(95)']).padStart(8)} ${fmtMs(v['p(99)']).padStart(8)} ${fmtMs(v.max).padStart(8)}${thresholdState(metric)}`
    );
  }
  for (const t of trends) {
    const x = m[t.name];
    if (!x) continue;
    const v = x.values;
    lines.push(
      `${t.label.padEnd(44)} ${fmtMs(v.med).padStart(8)} ${fmtMs(v['p(95)']).padStart(8)} ${fmtMs(v['p(99)']).padStart(8)} ${fmtMs(v.max).padStart(8)}${thresholdState(x)}`
    );
  }
  lines.push('', 'Verdict and correctness: see run.json / report.html in the report folder (written by the perf CLI).', '');
  return lines.join('\n');
}

// Removes setup_data before persistence because setup payloads commonly contain user/device/session data.
export function withoutSetupData<T extends Record<string, unknown>>(data: T): Omit<T, 'setup_data'> {
  const safe = { ...data };
  delete safe.setup_data;
  return safe;
}
