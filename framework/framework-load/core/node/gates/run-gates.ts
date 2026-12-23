// Runs every pre-run gate and returns one PASS/WARN/FAIL result per check. Fail = nothing is sent.
//   G1 profiles build plans     G2 allocation proof          G3 hosts                    G4 no hardcoding
//   G5 SQL read-only             G6 JS syntax                 G8 fixtures
//   G10 coding standards         G14 type check               G15 k6 version
//   G16 core has no project facts                             G17 docs name existing files
//   G18 Java exports exist, are fresh and match the project's bound endpoints

import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { checkProfiles } from './g01-profile.ts';
import { checkAllocation } from './g02-allocation.ts';
import { checkEnvironments } from './g03-environments.ts';
import { checkHardcoding } from './g04-hardcoding.ts';
import { checkSqlReadOnly } from './g05-sql.ts';
import { checkJsSyntax } from './g06-syntax.ts';
import { checkFixtures } from './g08-fixtures.ts';
import { checkStandardsGate } from './g10-standards.ts';
import { checkTypes } from './g14-typecheck.ts';
import { checkK6Version } from './g15-k6-version.ts';
import { checkCorePurity } from './g16-core-purity.ts';
import { checkDocPaths } from './g17-doc-paths.ts';
import { checkJavaExports } from './g18-java-exports.ts';
import { type GateOptions, gateResult } from './gate-types.ts';

// Runs all gates in a fixed order; the slow one (type check) can be skipped with opts.fast.
export function runGates(adapter: NodeAdapter, opts: GateOptions): GateResult[] {
  const out: GateResult[] = [];
  const profileGate = checkProfiles(adapter);
  out.push(...profileGate.results);
  for (const [name, profile] of Object.entries(profileGate.profiles)) out.push(...checkAllocation(adapter, name, profile));
  const runProfile = profileGate.profiles[opts.profileName];
  if (runProfile) out.push(...checkFixtures(adapter, runProfile, opts));
  else out.push(gateResult('G8', 'FAIL', `the run's profile "${opts.profileName}" is not a valid profile of this app`));
  out.push(
    ...checkEnvironments(adapter),
    ...checkJavaExports(adapter),
    ...checkHardcoding(adapter),
    ...checkSqlReadOnly(adapter),
    ...checkJsSyntax(adapter)
  );
  out.push(...checkStandardsGate(adapter));
  if (!opts.fast) out.push(...checkTypes());
  out.push(...checkK6Version(), ...checkCorePurity(), ...checkDocPaths(adapter));
  return out;
}
