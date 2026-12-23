// G17: documents only name repository files that exist (stale docs mislead people and agents).

import fs from 'node:fs';
import path from 'node:path';
import { rel, walk } from '../infra/file-walk.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';

// Local, gitignored-by-design files (secrets, env fixtures, generated data) may be named in docs without existing.
const LOCAL_ONLY = /config\/(fixtures\.[a-z0-9-]+\.json|\.env)$|\/data\/(pools|ledger)\//;
/** Repository root: tenants/... paths in docs are resolved against it. */
const MONOREPO = path.resolve(ROOT, '..', '..');

// Markdown files of the framework root, its docs/ and the app's load docs/.
function docFilesOf(adapter: NodeAdapter): string[] {
  return [
    path.join(ROOT, 'AGENTS.md'),
    path.join(ROOT, 'README.md'),
    path.join(ROOT, 'CONTRIBUTING.md'),
    ...walk(path.join(ROOT, 'docs'), (n) => n.endsWith('.md')),
    ...walk(path.join(adapter.dir, 'docs'), (n) => n.endsWith('.md')),
  ].filter((f) => fs.existsSync(f));
}

// Returns file:line for every backticked repo path in a doc that does not exist.
function stalePaths(file: string): string[] {
  const stale: string[] = [];
  fs.readFileSync(file, 'utf8')
    .split(/\r?\n/)
    .forEach((line, i) => {
      for (const m of line.matchAll(/`((?:core|tests|tenants)\/[A-Za-z0-9_./<>-]+\.(?:ts|json|sql|md|mjs|yml))`/g)) {
        const p = m[1] as string;
        if (p.includes('<')) continue; // a pattern such as tenants/<t>/..., not a file
        const base = p.startsWith('tenants/') ? MONOREPO : ROOT;
        if (!fs.existsSync(path.join(base, p)) && !LOCAL_ONLY.test(p)) stale.push(`${rel(file)}:${i + 1} ${p}`);
      }
      if (/`(?:src|scripts)\/[A-Za-z0-9_./-]+`/.test(line)) stale.push(`${rel(file)}:${i + 1} pre-framework path (src/ or scripts/)`);
    });
  return stale;
}

// Checks every doc for stale repo paths.
export function checkDocPaths(adapter: NodeAdapter): GateResult[] {
  const files = docFilesOf(adapter);
  const stale = files.flatMap(stalePaths);
  if (stale.length) return [gateResult('G17', 'FAIL', `docs reference paths that do not exist:\n      - ${bullets(stale)}`)];
  return [gateResult('G17', 'PASS', `${files.length} docs reference only existing repo paths`)];
}
