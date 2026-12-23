// G2: no consumable unit is ever given to two iterations or taken from outside its flow's slice.

import type { Profile } from '../../common/contracts/profile.ts';
import { allocateUnits } from '../../common/planning/allocate-units.ts';
import { buildPlan } from '../../common/planning/build-plan.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import type { GateResult } from '../record/run-record.ts';
import { gateResult } from './gate-types.ts';

// Replays every level's allocation and returns the first overlap or out-of-slice unit, or null when it is clean.
function findAllocationProblem(adapter: NodeAdapter, profile: Profile): string | null {
  for (const name of Object.keys(profile.levels)) {
    const plan = buildPlan(profile, name, adapter.workload);
    for (const [kind, k] of Object.entries(plan.budget.kinds)) {
      for (const [flow, slice] of Object.entries(k.slices)) {
        const used = new Set<string>();
        const iterations = Math.ceil((plan.iterations[flow] || 0) * plan.budget.margin);
        for (let i = 0; i < iterations; i++) {
          const a = allocateUnits(plan.budget, kind, flow, i);
          if (!a?.indexes) continue;
          for (const idx of a.indexes) {
            const key = `${a.partition}:${idx}`;
            if (used.has(key)) return `level ${name} ${kind} flow ${flow}: unit ${key} allocated twice`;
            if (idx < slice.offset || idx >= slice.offset + slice.need)
              return `level ${name} ${kind} flow ${flow}: index ${idx} outside its slice`;
            used.add(key);
          }
        }
      }
    }
  }
  return null;
}

// Gate result for the allocation proof.
export function checkAllocation(adapter: NodeAdapter, name: string, profile: Profile): GateResult[] {
  const problem = findAllocationProblem(adapter, profile);
  if (problem) return [gateResult('G2', 'FAIL', `profile ${name}: ${problem}`)];
  return [
    gateResult('G2', 'PASS', `profile ${name}: consumable allocation is collision-free and stays inside each flow slice for every level`),
  ];
}
