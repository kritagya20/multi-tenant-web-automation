// BaseLoadAdapter: an app that defines only what it has gets answers that let a run go ahead, and no feature it did not ask for.

import assert from 'node:assert/strict';
import path from 'node:path';
import { describe, it } from 'node:test';
import type { CheckResult, NodeAdapter } from '../../core/node/project/adapter-contract.ts';
import { BaseLoadAdapter } from '../../core/node/project/base-load-adapter.ts';
import { ROOT } from '../../core/node/infra/repo-root.ts';
import { SAMPLE_PROJECT, SAMPLE_WORKLOAD } from '../support/plan-fixtures.ts';

class MinimalAdapter extends BaseLoadAdapter {
  readonly definition = SAMPLE_PROJECT;
  readonly workload = SAMPLE_WORKLOAD;

  async reconcile(): Promise<CheckResult[]> {
    return [];
  }
}

describe('BaseLoadAdapter', () => {
  const adapter: NodeAdapter = new MinimalAdapter(path.join(ROOT, 'sample'));

  it('has one partition and no fixtures to complain about', () => {
    assert.equal(adapter.availablePartitions('local', { _: [] }), 1);
    assert.deepEqual(adapter.partitionIds('local', { _: [] }, 2), [1, 2]);
    assert.deepEqual(adapter.validateFixtures('local', 1), []);
  });

  it('leaves optional features off, so the run skips those steps', () => {
    for (const feature of ['data', 'reporting', 'preRun', 'startMock'] as const) assert.equal(adapter[feature], undefined, feature);
    assert.deepEqual(adapter.tools, {});
  });

  it('points the standards at the folders of the template', () => {
    assert.equal(adapter.standards.flowsDir, 'sample/flows');
    assert.equal(adapter.standards.k6Entry, 'sample/k6/main.ts');
  });
});
