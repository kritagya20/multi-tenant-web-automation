// Writes run.json, report.html and junit.xml of a run into its report folder.

import fs from 'node:fs';
import path from 'node:path';
import type { RunRecord } from '../record/run-record.ts';
import { renderHtml } from './html-report.ts';
import { renderJunit } from './junit-report.ts';

// Writes run.json, report.html and junit.xml for a run into its report folder.
export function writeArtifacts(dir: string, rec: RunRecord): void {
  fs.writeFileSync(path.join(dir, 'run.json'), JSON.stringify(rec, null, 2));
  fs.writeFileSync(path.join(dir, 'report.html'), renderHtml(rec));
  fs.writeFileSync(path.join(dir, 'junit.xml'), renderJunit(rec));
}
