// Builds junit.xml for CI tools from a run record.

import type { RunRecord } from '../record/run-record.ts';
import { esc } from './escape-text.ts';

// Builds junit.xml (gates, thresholds, reconcile checks, verdict) for CI tools from a run record.
export function renderJunit(rec: RunRecord): string {
  const cases: { name: string; failure?: string }[] = [];
  for (const g of rec.gates) cases.push({ name: `gate ${g.id}`, failure: g.level === 'FAIL' ? g.msg : undefined });
  for (const t of rec.load.failedThresholds) cases.push({ name: `threshold ${t}`, failure: 'threshold failed' });
  for (const r of rec.correctness.results) cases.push({ name: `reconcile ${r.id}`, failure: r.status === 'FAIL' ? r.message : undefined });
  cases.push({
    name: 'verdict',
    failure: rec.verdict.verdict === 'PASS' ? undefined : `${rec.verdict.verdict}: ${rec.verdict.reasons.join('; ')}`,
  });
  const failures = cases.filter((c) => c.failure).length;
  const m = rec.meta as any;
  return `<?xml version="1.0" encoding="UTF-8"?>\n<testsuite name="${esc(`${m.project}.${m.level}`)}" tests="${cases.length}" failures="${failures}">\n${cases
    .map(
      (c) =>
        `  <testcase classname="${esc(m.project)}" name="${esc(c.name)}">${c.failure ? `<failure message="${esc(c.failure.slice(0, 500))}"/>` : ''}</testcase>`
    )
    .join('\n')}\n</testsuite>\n`;
}
