// Planning: levels, arrival rates, the budget of consumable units, thresholds and profile validation.

import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { allocateUnits } from '../../core/common/planning/allocate-units.ts';
import { iterationsForStages } from '../../core/common/planning/arrival-scenario.ts';
import { buildPlan } from '../../core/common/planning/build-plan.ts';
import { buildThresholds } from '../../core/common/planning/build-thresholds.ts';
import { resolveLevel } from '../../core/common/planning/resolve-level.ts';
import { validateProfile } from '../../core/common/planning/validate-profile.ts';
import { SAMPLE_PROJECT, SAMPLE_WORKLOAD, sampleProfile } from '../support/plan-fixtures.ts';

describe('resolveLevel', () => {
  it('merges a level over the defaults one level deep', () => {
    const level = resolveLevel(sampleProfile(), 'L0');
    assert.deepEqual(level.thinkTimeSeconds, { min: 1, max: 1 });
    assert.equal(level.estimatedIterationSeconds?.order, 4);
  });

  it('names the known levels when the level does not exist', () => {
    assert.throws(() => resolveLevel(sampleProfile(), 'L9'), /Unknown level "L9".*L0, L1/);
  });
});

describe('buildPlan', () => {
  it('runs each smoke flow once, one after the other', () => {
    const plan = buildPlan(sampleProfile(), 'L0', SAMPLE_WORKLOAD);
    assert.deepEqual(Object.keys(plan.scenarios), ['smoke_browse', 'smoke_order']);
    assert.deepEqual(plan.iterations, { browse: 1, order: 1 });
    assert.equal(plan.scenarios.smoke_browse?.startTime, '0s');
    // browse may take 2 * 3 + 15 seconds, and 10 seconds are left between flows
    assert.equal(plan.scenarios.smoke_order?.startTime, '31s');
  });

  it('counts the iterations under the ramps', () => {
    const stages = [
      { duration: '1m', factor: 1 },
      { duration: '1m', factor: 1 },
    ];
    assert.equal(iterationsForStages(3600, stages), 90);
  });

  it('never gives a scenario more VUs than the safety limit', () => {
    const profile = sampleProfile();
    profile.safety.maxVUs = 3;
    const plan = buildPlan(profile, 'L1', SAMPLE_WORKLOAD);
    for (const scenario of Object.values(plan.scenarios)) assert.ok(Number(scenario.maxVUs) <= 3);
  });

  it('leaves out skipped flows and refuses unknown ones', () => {
    const plan = buildPlan(sampleProfile(), 'L1', SAMPLE_WORKLOAD, { skipFlows: ['order'] });
    assert.deepEqual(Object.keys(plan.scenarios), ['browse']);
    assert.deepEqual(plan.budget.kinds, {});
    assert.throws(() => buildPlan(sampleProfile(), 'L1', SAMPLE_WORKLOAD, { skipFlows: ['nope'] }), /unknown flows: nope/);
  });

  it('refuses a level that needs more partitions than the fixtures have', () => {
    assert.throws(() => buildPlan(sampleProfile(), 'L1', SAMPLE_WORKLOAD, { availablePartitions: 1 }), /needs 2 partitions/);
  });
});

describe('allocateUnits', () => {
  it('never gives a unit to two iterations and reports an exhausted slice', () => {
    const { budget, iterations } = buildPlan(sampleProfile(), 'L1', SAMPLE_WORKLOAD);
    const used = new Set<string>();
    for (let i = 0; i < Math.ceil(iterations.order as number); i++) {
      const units = allocateUnits(budget, 'item', 'order', i);
      assert.equal(units?.indexes?.length, 3);
      for (const index of units.indexes) {
        const key = `${units.partition}:${index}`;
        assert.ok(!used.has(key), `unit ${key} was given out twice`);
        used.add(key);
      }
    }
    assert.equal(allocateUnits(budget, 'item', 'order', 100000)?.indexes, null);
    assert.equal(allocateUnits(budget, 'item', 'browse', 0), null);
  });
});

describe('buildThresholds', () => {
  it('registers a p95 only for steps the plan sends', () => {
    const plan = buildPlan(sampleProfile(), 'L1', SAMPLE_WORKLOAD, { skipFlows: ['order'] });
    const thresholds = buildThresholds(sampleProfile(), plan, SAMPLE_PROJECT);
    assert.deepEqual(thresholds['http_req_duration{step:open_list}'], ['p(95)<100']);
    assert.equal(thresholds['http_req_duration{step:create_order}'], undefined);
  });

  it('aborts at the first count of an abort metric and tolerates no unexpected response in smoke', () => {
    const thresholds = buildThresholds(sampleProfile(), buildPlan(sampleProfile(), 'L0', SAMPLE_WORKLOAD), SAMPLE_PROJECT);
    assert.deepEqual(thresholds.wrong_total, [{ threshold: 'count<1', abortOnFail: true }]);
    assert.deepEqual(thresholds.unexpected_response, ['rate<=0']);
  });
});

describe('validateProfile', () => {
  it('accepts a valid profile', () => {
    assert.deepEqual(validateProfile(sampleProfile(), SAMPLE_WORKLOAD), []);
  });

  it('returns every problem, not only the first', () => {
    const profile = sampleProfile();
    profile.activeLevel = 'L7';
    profile.safety.maxVUs = 0;
    profile.thresholds.flowSuccessRateMin = 2;
    const errors = validateProfile(profile, SAMPLE_WORKLOAD).join('\n');
    assert.match(errors, /activeLevel "L7"/);
    assert.match(errors, /safety.maxVUs/);
    assert.match(errors, /flowSuccessRateMin/);
  });
});
