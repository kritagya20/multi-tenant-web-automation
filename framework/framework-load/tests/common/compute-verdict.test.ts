// The verdict: INVALID means the test was broken, FAIL means the system was, and INVALID wins.

import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { computeVerdict, type VerdictInput } from '../../core/common/verdict/compute-verdict.ts';

const CLEAN_RUN: VerdictInput = {
  gatesOk: true,
  preflightOk: true,
  dataOk: true,
  k6Ran: true,
  k6ExitCode: 0,
  requestsSent: 100,
  counters: {},
  abortMetrics: [
    { name: 'wrong_total', meaning: 'defect' },
    { name: 'login_lost', meaning: 'invalid' },
  ],
  failedThresholds: [],
  droppedIterations: 0,
  maxDroppedIterations: 0,
  generatorCpuP90: 20,
  generatorCpuMaxPercent: 80,
  reconcile: 'PASS',
  reconcileRequired: true,
  reportingOk: true,
};

const CASES: [string, Partial<VerdictInput>, string][] = [
  ['a clean run', {}, 'PASS'],
  ['a missed threshold', { k6ExitCode: 99, failedThresholds: ['checks: rate>0.99'] }, 'FAIL'],
  ['wrong data after the run', { reconcile: 'FAIL' }, 'FAIL'],
  ['a defect counter', { counters: { wrong_total: 1 } }, 'FAIL'],
  ['a broken-test counter', { counters: { login_lost: 1 } }, 'INVALID'],
  ['a failed gate', { gatesOk: false, k6Ran: false, requestsSent: 0 }, 'INVALID'],
  ['a failed preflight', { preflightOk: false }, 'INVALID'],
  ['no request sent', { requestsSent: 0 }, 'INVALID'],
  ['a k6 script error', { k6ExitCode: 107 }, 'INVALID'],
  ['dropped iterations', { droppedIterations: 1 }, 'INVALID'],
  ['an overloaded generator', { generatorCpuP90: 95 }, 'INVALID'],
  ['an exhausted data pool', { counters: { pool_exhausted: 1 } }, 'INVALID'],
  ['a required check that did not run', { reconcile: 'NOT_RUN' }, 'INVALID'],
  ['a slow system measured by an overloaded generator', { failedThresholds: ['x: p(95)<1'], generatorCpuP90: 95 }, 'INVALID'],
];

describe('computeVerdict', () => {
  for (const [name, change, expected] of CASES)
    it(`${name} is ${expected}`, () => {
      const result = computeVerdict({ ...CLEAN_RUN, ...change });
      assert.equal(result.verdict, expected, result.reasons.join('; '));
      assert.equal(result.reasons.length === 0, expected === 'PASS');
    });
});
