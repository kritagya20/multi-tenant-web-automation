// G4: no hosts, tokens or passwords written in code (config files hold them). Comments may cite doc URLs.

import fs from 'node:fs';
import { rel } from '../infra/file-walk.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';
import { gateSourceFiles } from './gate-source-files.ts';

const RULES: [RegExp, string][] = [
  [
    /https?:\/\/(?!localhost|127\.0\.0\.1)[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?!test(?:[/:'"`\s?#]|$))[a-z]{2,}(?=[/:'"`\s?#]|$)/i,
    'hardcoded URL (hosts belong in config/environments.json)',
  ],
  [/\bBearer\s+[A-Za-z0-9._-]{20,}/, 'hardcoded bearer token'],
  [/password\s*[:=]\s*['"][^'"$]{3,}['"]/i, 'hardcoded password'],
  [/\b[0-9a-f]{32,}\b/i, 'long hex literal (possible token/secret)'],
];

// Scans every source file line by line (skipping comment lines) for the patterns above.
export function checkHardcoding(adapter: NodeAdapter): GateResult[] {
  const files = gateSourceFiles(adapter);
  const hits: string[] = [];
  for (const f of files) {
    fs.readFileSync(f, 'utf8')
      .split(/\r?\n/)
      .forEach((line, i) => {
        if (/^\s*(\/\/|#|\*)/.test(line)) return;
        for (const [re, why] of RULES) if (re.test(line)) hits.push(`${rel(f)}:${i + 1} ${why}`);
      });
  }
  if (hits.length) return [gateResult('G4', 'FAIL', `hardcoding found:\n      - ${bullets(hits)}`)];
  return [gateResult('G4', 'PASS', `no hardcoded hosts/tokens/passwords in ${files.length} source files`)];
}
