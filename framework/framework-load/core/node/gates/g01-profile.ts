// G1: every load profile of the app is valid and every level of each builds a plan.

import type { Profile } from '../../common/contracts/profile.ts';
import { buildPlan } from '../../common/planning/build-plan.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import { listProfiles, loadProfile } from '../project/run-context.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';

// Loads every profile and builds every level's plan; returns the loaded profiles for the gates that need them.
export function checkProfiles(adapter: NodeAdapter): { results: GateResult[]; profiles: Record<string, Profile> } {
  const names = listProfiles(adapter);
  if (!names.length)
    return {
      results: [gateResult('G1', 'FAIL', `no load profile in ${adapter.definition.paths.profiles}/ (one JSON per use case)`)],
      profiles: {},
    };
  const results: GateResult[] = [];
  const profiles: Record<string, Profile> = {};
  for (const name of names) {
    try {
      const profile = loadProfile(adapter, name);
      for (const level of Object.keys(profile.levels)) buildPlan(profile, level, adapter.workload);
      profiles[name] = profile;
      results.push(
        gateResult(
          'G1',
          'PASS',
          `profile ${name} valid; ${Object.keys(profile.levels).length} levels build plans (active: ${profile.activeLevel})`
        )
      );
    } catch (e) {
      results.push(gateResult('G1', 'FAIL', `profile ${name}: ${(e as Error).message}`));
    }
  }
  return { results, profiles };
}
