// Lists files under a folder and builds repo-relative paths.

import fs from 'node:fs';
import path from 'node:path';
import { ROOT } from './repo-root.ts';

// Lists files under a folder that match a name filter, skipping node_modules, reports and generated data.
export function walk(dir: string, filter: (name: string) => boolean, out: string[] = []): string[] {
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (['node_modules', '.git', 'reports'].includes(entry.name)) continue;
      // Generated data (pools, ledger) lives directly under a project's data/ folder; data/sql/pools is source.
      if (['pools', 'ledger'].includes(entry.name) && path.basename(dir) === 'data') continue;
      walk(full, filter, out);
    } else if (filter(entry.name)) out.push(full);
  }
  return out;
}

// Repo-relative path with forward slashes, for readable messages.
export const rel = (full: string): string => path.relative(ROOT, full).split(path.sep).join('/');
