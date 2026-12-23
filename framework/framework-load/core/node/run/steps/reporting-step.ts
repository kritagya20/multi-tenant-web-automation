// Run step 6: asks the project adapter for read-only business tables and writes generic detailed-report artifacts.

import fs from 'node:fs';
import path from 'node:path';
import { writeBusinessTables } from '../../report/detail-artifacts.ts';
import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Collects project-owned report tables without teaching core any project vocabulary.
export async function reportingStep(s: RunSession): Promise<void> {
  const collector = s.ctx.adapter.reporting;
  if (!collector) {
    s.rec.reporting = { status: 'NOT_RUN', tables: {} };
    return;
  }
  printStep('Detailed business reporting (read-only)');
  const telemetryFile = path.join(s.dir, 'telemetry.ndjson.gz');
  try {
    const collection = await collector.collect(
      s.ctx,
      { start: s.window.start, end: s.window.end || new Date().toISOString() },
      fs.existsSync(telemetryFile) ? telemetryFile : null,
      s.rec.load.counters
    );
    s.rec.reporting = await writeBusinessTables(s.dir, collection.tables, s.ctx.profile.reporting || {});
    if (collection.issues?.length) {
      s.rec.reporting.status = 'INCOMPLETE';
      s.rec.reporting.error = collection.issues.join('; ');
    }
  } catch (error) {
    s.rec.reporting = { status: 'ERROR', error: (error as Error).message, tables: {} };
  }
}
