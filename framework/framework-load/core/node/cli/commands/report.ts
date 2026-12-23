// perf report --run <id>: rebuilds report.html and junit.xml from a recorded run.json.

import path from 'node:path';
import { ROOT } from '../../infra/repo-root.ts';
import type { Ctx } from '../../project/adapter-contract.ts';
import { writeArtifacts } from '../../report/write-artifacts.ts';
import { validateArtifact } from '../../report/detail-artifacts.ts';
import { loadRecord } from '../load-record.ts';

// Rewrites the report files of a run from its run.json.
export function reportCommand(ctx: Ctx): number {
  const { dir, rec } = loadRecord(ctx, String(ctx.args.run));
  const manifests = [
    rec.telemetry?.artifact,
    rec.telemetry?.rawArtifact,
    ...Object.values(rec.telemetry?.exports || {}),
    rec.reporting?.artifact,
    ...Object.values(rec.reporting?.tables || {}).map((table) => table.artifact),
  ];
  const problems = manifests.map((artifact) => validateArtifact(dir, artifact)).filter(Boolean);
  if (problems.length) throw new Error(`cannot rebuild detailed report:\n - ${problems.join('\n - ')}`);
  writeArtifacts(dir, rec);
  console.log(`rebuilt ${path.relative(ROOT, dir)}/report.html and junit.xml`);
  return 0;
}
