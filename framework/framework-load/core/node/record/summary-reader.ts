// Reads k6 summary.json into the run record load section; percentile helper.

import fs from 'node:fs';
import { readJsonFile } from '../infra/json-files.ts';
import type { RunRecord, StepStats } from './run-record.ts';

// Returns the value when it is a finite number, otherwise null.
const num = (v: unknown): number | null => (typeof v === 'number' && Number.isFinite(v) ? v : null);

// True when every pass mark of a k6 metric held, false if one failed, null when it has none.
export function thresholdOk(metric: any): boolean | null {
  if (!metric || !metric.thresholds) return null;
  return !Object.values(metric.thresholds).some((t: any) => t.ok === false);
}

// Extracts count, p50, p95, p99, max and the threshold result from a k6 metric.
function stats(metric: any): StepStats {
  const v = (metric && metric.values) || {};
  return {
    count: Number(v.count || 0),
    p50: num(v.med),
    p95: num(v['p(95)']),
    p99: num(v['p(99)']),
    max: num(v.max),
    thresholdOk: thresholdOk(metric),
  };
}

// Reads k6's summary.json into the run record's load section (steps, flows, counters, rates).
export function loadFromSummary(summaryFile: string, counterNames: string[], trendNames: string[]): RunRecord['load'] {
  const empty: RunRecord['load'] = {
    ran: false,
    k6ExitCode: null,
    steps: {},
    flows: {},
    counters: {},
    rates: {},
    trends: {},
    failedThresholds: [],
    droppedIterations: 0,
    httpRequests: 0,
  };
  if (!fs.existsSync(summaryFile)) return empty;
  const m = (readJsonFile(summaryFile).data || {}).metrics || {};
  const out = { ...empty, ran: true };
  for (const [key, metric] of Object.entries<any>(m)) {
    const step = /^http_req_duration\{step:([^}]+)\}$/.exec(key);
    if (step) out.steps[step[1] as string] = stats(metric);
    const fs1 = /^flow_success\{flow:([^}]+)\}$/.exec(key);
    if (fs1)
      (out.flows[fs1[1] as string] = out.flows[fs1[1] as string] || { successRate: null, failures: null }).successRate = num(
        metric.values.rate
      );
    const ff = /^flow_failure\{flow:([^}]+)\}$/.exec(key);
    if (ff)
      (out.flows[ff[1] as string] = out.flows[ff[1] as string] || { successRate: null, failures: null }).failures = Number(
        metric.values.count || 0
      );
    for (const [expr, t] of Object.entries<any>(metric.thresholds || {})) if (t.ok === false) out.failedThresholds.push(`${key}: ${expr}`);
  }
  for (const c of [...counterNames, 'pool_exhausted', 'perf_business_event']) out.counters[c] = m[c] ? Number(m[c].values.count || 0) : 0;
  for (const r of ['flow_success', 'unexpected_response', 'checks', 'http_req_failed']) out.rates[r] = m[r] ? num(m[r].values.rate) : null;
  for (const t of trendNames) if (m[t]) out.trends[t] = stats(m[t]);
  out.droppedIterations = m.dropped_iterations ? Number(m.dropped_iterations.values.count || 0) : 0;
  out.httpRequests = m.http_reqs ? Number(m.http_reqs.values.count || 0) : 0;
  return out;
}

// Returns the p-th percentile of a list of numbers, or null for an empty list.
export function percentile(values: number[], p: number): number | null {
  if (!values.length) return null;
  const s = [...values].sort((a, b) => a - b);
  return s[Math.min(s.length - 1, Math.ceil((p / 100) * s.length) - 1)] as number;
}
