// G8: the fixtures file of the environment is structurally valid for the chosen level.

import type { Profile } from '../../common/contracts/profile.ts';
import { buildPlan } from '../../common/planning/build-plan.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { bullets, gateResult } from './gate-types.ts';
import type { GateOptions } from './gate-types.ts';

// Asks the project to validate its fixtures for the number of partitions the level needs.
export function checkFixtures(adapter: NodeAdapter, profile: Profile, opts: GateOptions): GateResult[] {
  const plan = buildPlan(profile, opts.levelName || profile.activeLevel, adapter.workload);
  const errors = adapter.validateFixtures(opts.envName, plan.budget.partitions);
  if (errors === null) {
    return [
      gateResult(
        'G8',
        'WARN',
        `config/fixtures.${opts.envName}.json not found - create it (fields: the app's definition/fixtures-schema.ts; copy fixtures.mock.json when the app has one) with the partitions reserved for load tests`
      ),
    ];
  }
  if (errors.length) {
    return [gateResult('G8', 'FAIL', `fixtures.${opts.envName}.json invalid for level ${plan.level.name}:\n      - ${bullets(errors)}`)];
  }
  return [
    gateResult('G8', 'PASS', `fixtures.${opts.envName}.json valid for level ${plan.level.name} (${plan.budget.partitions} partition(s))`),
  ];
}
