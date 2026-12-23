// One-line summary of a run for the history file.

import type { RunRecord } from '../record/run-record.ts';

// One-line summary of a run for <app module>/ExtentReports/<tenant>-<app>/load/history.ndjson.
export function historyLine(rec: RunRecord): Record<string, unknown> {
  const m = rec.meta as any;
  return {
    runId: m.runId,
    profile: m.profile,
    env: m.env,
    level: m.level,
    verdict: rec.verdict.verdict,
    at: m.createdAt,
    git: m.git?.sha,
    k6: m.versions?.k6,
    host: m.host?.hostname,
    p95: Object.fromEntries(Object.entries(rec.load.steps).map(([s, x]) => [s, x.p95])),
  };
}
