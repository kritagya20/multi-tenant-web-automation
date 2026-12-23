// Source files the code-level gates (G4 hardcoding, G6 syntax) look at: core, the app's load folder, and any leftover
// scripts folder.

import path from 'node:path';
import { walk } from '../infra/file-walk.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';

// Lists the code files of core/, the app's load folder and scripts/ (if it exists).
export function gateSourceFiles(adapter: NodeAdapter): string[] {
  return [
    ...walk(path.join(ROOT, 'core'), (n) => /\.(ts|mjs|js)$/.test(n)),
    ...walk(adapter.dir, (n) => /\.(ts|mjs|js|ps1)$/.test(n)),
    ...walk(path.join(ROOT, 'scripts'), (n) => /\.(mjs|ps1)$/.test(n)),
  ];
}
