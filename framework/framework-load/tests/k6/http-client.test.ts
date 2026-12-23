// HttpClient: what is sent for a step, and how an answer is counted and typed.

import assert from 'node:assert/strict';
import { beforeEach, describe, it, mock } from 'node:test';
import type { Endpoint } from '../../core/common/contracts/project-definition.ts';
import { HttpClient } from '../../core/k6/http/http-client.ts';
import type { HttpSetup } from '../../core/k6/http/http-types.ts';
import { recorded, resetK6, samplesOf, server } from '../support/k6-stand-in.ts';

type Step = 'get_order' | 'create_order';

const READ: Endpoint = { service: 'shop', method: 'GET', path: '/orders/{id}', expected: [200], write: false, idempotencyKey: false };
const WRITE: Endpoint = { service: 'shop', method: 'POST', path: '/orders', expected: [201], write: true, idempotencyKey: true };

// A client of a small shop; `change` replaces parts of its setup.
function createClient(change: Partial<HttpSetup> = {}): HttpClient<Step> {
  return new HttpClient<Step>({
    endpoints: { get_order: READ, create_order: WRITE },
    baseUrls: { shop: 'https://shop.example.test/api' },
    runId: 'run-1',
    config: {},
    headers: (session) => ({ Authorization: `Bearer ${session}` }),
    ...change,
  });
}

describe('HttpClient', () => {
  let warnings = 0;

  beforeEach(() => {
    resetK6();
    warnings = 0;
    mock.method(console, 'warn', () => {
      warnings += 1;
    });
    server.answer = () => ({ status: 200, body: '{"data":{"id":7},"meta":{"correlation_id":"c-1"}}' });
  });

  it('fills the path and the query, leaves out empty values and tags the request with its step', () => {
    createClient().call('get_order', { params: { id: 'a/b' }, query: { page: 1, filter: '', sort: undefined } });
    const [request] = recorded.requests;
    assert.equal(request?.url, 'https://shop.example.test/api/orders/a%2Fb?page=1');
    assert.deepEqual(request?.params.tags, { step: 'get_order', name: 'GET shop:/orders/{id}' });
  });

  it('refuses a call without its path parameter before sending anything', () => {
    assert.throws(() => createClient().call('get_order'), /path parameter \{id\} missing/);
    assert.equal(recorded.requests.length, 0);
  });

  it('adds the session, an idempotency key for writes and the trace headers; the headers of the call win', () => {
    server.answer = () => ({ status: 201, body: '' });
    createClient().call('create_order', { session: 's1', body: { item: 1 }, headers: { Accept: 'text/plain' } });
    const headers = recorded.requests[0]?.params.headers as Record<string, string>;
    assert.equal(headers.Authorization, 'Bearer s1');
    assert.equal(headers.Accept, 'text/plain');
    assert.equal(headers['X-Run-Id'], 'run-1');
    assert.ok(headers['Idempotency-Key']);
    assert.equal(recorded.requests[0]?.body, '{"item":1}');
  });

  it('leaves out optional headers the profile turns off', () => {
    server.answer = () => ({ status: 201, body: '' });
    createClient({ config: { sendIdempotencyKey: false, sendTraceHeaders: false, timeout: '5s' } }).call('create_order');
    assert.deepEqual(recorded.requests[0]?.params.headers, { Accept: 'application/json' });
    assert.equal(recorded.requests[0]?.params.timeout, '5s');
  });

  it('returns the data field typed by the caller', () => {
    const result = createClient().call<{ id: number }>('get_order', { params: { id: 7 } });
    assert.equal(result.ok, true);
    assert.equal(result.data.id, 7);
  });

  it('counts an unexpected status and details only the first ones of a load run', () => {
    server.answer = () => ({ status: 500, body: '<html>down</html>' });
    const client = createClient({ config: { logUnexpectedPerVu: 2 } });
    for (let i = 0; i < 4; i++) assert.equal(client.call('get_order', { params: { id: i } }).ok, false);
    assert.deepEqual(
      samplesOf('unexpected_response').map((sample) => sample.value),
      [true, true, true, true]
    );
    assert.equal(warnings, 2);
  });

  it('keeps two clients apart', () => {
    createClient().call('get_order', { params: { id: 1 } });
    createClient({ baseUrls: { shop: 'https://other.example.test' } }).call('get_order', { params: { id: 1 } });
    assert.deepEqual(
      recorded.requests.map((request) => new URL(request.url).host),
      ['shop.example.test', 'other.example.test']
    );
  });

  it('answers a batch in the order it was asked', () => {
    server.answer = (request) => ({ status: 200, body: `{"data":"${request.url.slice(-1)}"}` });
    const results = createClient().batch<string>([1, 2, 3].map((id) => ({ step: 'get_order', opts: { params: { id } } })));
    assert.deepEqual(
      results.map((result) => result.data),
      ['1', '2', '3']
    );
  });
});
