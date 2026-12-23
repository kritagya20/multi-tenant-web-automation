// npm run lint, second half: Biome over the load flows that live in the app folders (tenants/<t>/src/load/<a>, or tenants/<t>/<t>-<a>/src/load).
// Biome only reads files under its own root, so each such folder has a biome.json that extends this repo's and is
// checked from its own folder. Exit code: 0 when every folder is clean.

import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { appLoadDirs } from '../infra/app-layout.ts';
import { ROOT } from '../infra/repo-root.ts';

const BIOME = path.join(ROOT, 'node_modules', '@biomejs', 'biome', 'bin', 'biome');

// Every app load folder (either layout, see infra/app-layout.ts) that has a biome.json.
function loadFolders(): string[] {
  return appLoadDirs()
    .map((a) => a.dir)
    .filter((dir) => fs.existsSync(path.join(dir, 'biome.json')));
}

let failed = 0;
for (const dir of loadFolders()) {
  console.log(`[lint] ${path.relative(ROOT, dir)}`);
  const r = spawnSync(process.execPath, [BIOME, 'check', '.'], { cwd: dir, stdio: 'inherit' });
  if (r.status !== 0) failed++;
}
process.exit(failed ? 1 : 0);
