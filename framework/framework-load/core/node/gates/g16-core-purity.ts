// G16: core/ names no app's request headers, so it stays reusable: header names belong to each app's load code. Only
// the engine's own headers (X-Request-Id, X-Run-Id) may appear. Strings ARE checked (header names live in strings);
// only comments are ignored.

import fs from 'node:fs';
import path from 'node:path';
import { rel, walk } from '../infra/file-walk.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';

// A quoted custom header name other than the engine's own
const APP_HEADER = /['"`]X-(?!Request-Id['"`]|Run-Id['"`])[A-Za-z0-9-]+['"`]/i;
const SELF = 'core/node/gates/g16-core-purity.ts';

// Blanks comments in source text so word searches only see real code.
function stripComments(text: string): string {
  return text.replace(/\/\*[\s\S]*?\*\//g, (m) => m.replace(/[^\n]/g, ' ')).replace(/(^|[^:'"`])\/\/[^\n]*/g, '$1');
}

// Searches every core file for app header names.
export function checkCorePurity(): GateResult[] {
  const hits: string[] = [];
  for (const f of walk(path.join(ROOT, 'core'), (n) => n.endsWith('.ts'))) {
    if (rel(f) === SELF) continue;
    stripComments(fs.readFileSync(f, 'utf8'))
      .split('\n')
      .forEach((line, i) => {
        const hit = APP_HEADER.exec(line);
        if (hit) hits.push(`${rel(f)}:${i + 1} ${hit[0]}`);
      });
  }
  if (hits.length) return [gateResult('G16', 'FAIL', `app header names in core code:\n      - ${bullets(hits)}`)];
  return [gateResult('G16', 'PASS', 'core code names no app headers')];
}
