// The host guard: the last thing between a wrong configuration and load on somebody else's server.

import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { resolveEnvironment } from '../../core/common/safety/environment-guard.ts';

// Resolves one environment with a single service.
function resolve(environment: Record<string, unknown>, denySubstrings: string[] = []) {
  return resolveEnvironment({ denySubstrings, environments: { stage: environment } }, 'stage', { shop: 'baseUrl' });
}

describe('resolveEnvironment', () => {
  it('accepts an allowed https host and drops the trailing slash', () => {
    const target = resolve({ baseUrl: 'https://stage.example.test/api/', allowedHosts: ['stage.example.test'] });
    assert.equal(target.urls.shop, 'https://stage.example.test/api');
  });

  it('refuses a host that is not on the allow-list', () => {
    assert.throws(() => resolve({ baseUrl: 'https://other.example.test', allowedHosts: ['stage.example.test'] }), /refusing to send load/);
  });

  it('refuses a denied host even when it is allowed', () => {
    const environment = { baseUrl: 'https://PROD.example.test', allowedHosts: ['prod.example.test'] };
    assert.throws(() => resolve(environment, ['prod']), /denied substring "prod"/);
  });

  it('refuses plain http except on this machine', () => {
    assert.throws(() => resolve({ baseUrl: 'http://stage.example.test', allowedHosts: ['stage.example.test'] }), /must use https/);
    assert.equal(resolve({ baseUrl: 'http://127.0.0.1:4173', allowedHosts: ['127.0.0.1'] }).urls.shop, 'http://127.0.0.1:4173');
  });

  it('refuses a mock data source on a remote host', () => {
    const environment = { baseUrl: 'https://stage.example.test', allowedHosts: ['stage.example.test'], dataSource: 'mock' };
    assert.throws(() => resolve(environment), /only allowed with localhost/);
  });

  it('refuses a missing URL and an unknown environment', () => {
    assert.throws(() => resolve({ allowedHosts: [] }), /is empty or not an http/);
    assert.throws(() => resolveEnvironment({ environments: {} }, 'stage', {}), /Unknown environment "stage"/);
  });
});
