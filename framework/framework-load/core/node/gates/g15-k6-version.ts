// G15: the installed k6 is the version pinned in package.json (engine upgrades are deliberate).

import path from 'node:path';
import { readJsonFile } from '../infra/json-files.ts';
import { k6Version } from '../infra/k6-info.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';

// Compares the installed k6 with package.json perf.k6Version.
export function checkK6Version(): GateResult[] {
  const pinned = readJsonFile(path.join(ROOT, 'package.json')).perf.k6Version;
  const installed = k6Version();
  if (!installed) return [gateResult('G15', 'FAIL', 'k6 is not on PATH (winget install GrafanaLabs.k6)')];
  if (installed !== pinned) {
    return [
      gateResult(
        'G15',
        'FAIL',
        `k6 ${installed} installed, ${pinned} pinned in package.json perf.k6Version - upgrade deliberately (release notes), then update the pin`
      ),
    ];
  }
  return [gateResult('G15', 'PASS', `k6 ${installed} = pinned version`)];
}
