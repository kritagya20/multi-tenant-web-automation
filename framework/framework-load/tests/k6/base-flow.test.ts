// BaseFlow: whatever a flow does, each iteration is counted exactly once, with the reason that came first.

import assert from 'node:assert/strict';
import { beforeEach, describe, it, mock } from 'node:test';
import { BaseFlow, type FlowContext } from '../../core/k6/flow/base-flow.ts';
import { recorded, resetK6, samplesOf } from '../support/k6-stand-in.ts';

// A flow whose journey is given by the test.
class SampleFlow extends BaseFlow<FlowContext, string> {
  readonly name = 'sampleFlow';
  journey: (data: string) => void = () => {};

  protected execute(data: string): void {
    this.journey(data);
  }

  mustHold(ok: boolean, reason: string): void {
    this.require(ok, reason);
  }

  shouldHold(ok: boolean, reason: string): void {
    this.expect(ok, reason);
  }

  pause(): void {
    this.think();
  }
}

// The one outcome of the last iteration: true, or the reason of the failure.
function outcome(): unknown {
  const successes = samplesOf('flow_success');
  assert.equal(successes.length, 1, 'an iteration must be counted exactly once');
  assert.deepEqual(successes[0]?.tags, { flow: 'sampleFlow' });
  const failures = samplesOf('flow_failure');
  if (successes[0]?.value === true) {
    assert.equal(failures.length, 0);
    return true;
  }
  assert.equal(failures.length, 1);
  return failures[0]?.tags.reason;
}

describe('BaseFlow', () => {
  const flow = new SampleFlow({ level: { thinkTimeSeconds: { min: 2, max: 2 } } });

  beforeEach(() => {
    resetK6();
    mock.method(console, 'error', () => {});
  });

  it('counts a journey that ends as a success and passes the setup data on', () => {
    let received = '';
    flow.journey = (data) => {
      received = data;
    };
    flow.toScenario()('from setup');
    assert.equal(received, 'from setup');
    assert.equal(outcome(), true);
  });

  it('stops at a failed require', () => {
    let isReached = false;
    flow.journey = () => {
      flow.mustHold(false, 'no_order');
      isReached = true;
    };
    flow.run('');
    assert.equal(outcome(), 'no_order');
    assert.equal(isReached, false);
  });

  it('goes on after a failed expect and reports the first reason', () => {
    let isReached = false;
    flow.journey = () => {
      flow.shouldHold(false, 'first');
      flow.shouldHold(false, 'second');
      isReached = true;
      flow.mustHold(false, 'third');
    };
    flow.run('');
    assert.equal(outcome(), 'first');
    assert.equal(isReached, true);
  });

  it('counts a crash as one failed iteration and does not throw', () => {
    flow.journey = () => {
      throw new TypeError('undefined is not a function');
    };
    assert.doesNotThrow(() => flow.run(''));
    assert.equal(outcome(), 'exception');
  });

  it('forgets the failure of the iteration before', () => {
    flow.journey = () => flow.shouldHold(false, 'once');
    flow.run('');
    resetK6();
    flow.journey = () => {};
    flow.run('');
    assert.equal(outcome(), true);
  });

  it('thinks for the time of the level', () => {
    flow.journey = () => flow.pause();
    flow.run('');
    assert.deepEqual(recorded.sleeps, [2]);
  });
});
