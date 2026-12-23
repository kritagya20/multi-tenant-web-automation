// Turns a catalog step plus options into a ready-to-send request (URL, headers, tags, expected statuses).

import http from 'k6/http';
import { uuidV4 } from '../../common/units/random.ts';
import type { Endpoint } from '../../common/contracts/project-definition.ts';
import type { CallOpts, HttpSetup, Prepared } from './http-types.ts';

const DEFAULT_TIMEOUT = '60s';

export class RequestBuilder {
  private readonly setup: HttpSetup;
  /** k6's "these statuses are expected" markers, one per list of statuses. */
  private readonly statusMarkers = new Map<string, ReturnType<typeof http.expectedStatuses>>();

  constructor(setup: HttpSetup) {
    this.setup = setup;
  }

  /** Builds the request of a step: method, URL, body, k6 params and expected statuses. */
  prepare(step: string, opts: CallOpts): Prepared {
    const endpoint = this.endpointOf(step);
    const expected = opts.expected || endpoint.expected;
    const requestId = uuidV4();
    const { traceContext, logWhere, config } = this.setup;
    return {
      step,
      service: endpoint.service,
      route: endpoint.path,
      method: endpoint.method,
      url: this.buildUrl(step, opts),
      body: opts.body === undefined || opts.body === null ? null : JSON.stringify(opts.body),
      expected,
      requestId,
      traceContext: opts.session && traceContext ? traceContext(opts.session) : {},
      where: opts.session && logWhere ? logWhere(opts.session) : '',
      params: {
        headers: this.buildHeaders(step, endpoint, opts, requestId),
        tags: { step, name: `${endpoint.method} ${endpoint.service}:${endpoint.path}` },
        redirects: 0,
        timeout: config.timeout || DEFAULT_TIMEOUT,
        responseCallback: this.markExpected(expected),
      },
    };
  }

  /** Fills {param} placeholders and appends the query string. */
  buildUrl(step: string, opts: CallOpts = {}): string {
    const endpoint = this.endpointOf(step);
    const base = this.setup.baseUrls[endpoint.service];
    if (!base) throw new Error(`no base URL for service "${endpoint.service}" (step ${step})`);
    const path = endpoint.path.replace(/\{(\w+)\}/g, (_match, key: string) => {
      const value = opts.params ? opts.params[key] : undefined;
      if (value === undefined || value === null || value === '') throw new Error(`step ${step}: path parameter {${key}} missing`);
      return encodeURIComponent(String(value));
    });
    const query = Object.entries(opts.query || {})
      .filter(([, value]) => value !== undefined && value !== null && value !== '')
      .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
      .join('&');
    return `${base}${path}${query ? `?${query}` : ''}`;
  }

  // Looks a step name up in the endpoint catalog; throws when the step is unknown.
  private endpointOf(step: string): Endpoint {
    const endpoint = this.setup.endpoints[step];
    if (!endpoint) throw new Error(`step "${step}" is not in the project endpoint catalog`);
    return endpoint;
  }

  // Request headers: JSON, project auth, Idempotency-Key where the step asks for it, X-Request-Id and X-Run-Id. The call's own win.
  private buildHeaders(step: string, endpoint: Endpoint, opts: CallOpts, requestId: string): Record<string, string> {
    const { config, runId } = this.setup;
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (opts.body !== undefined && opts.body !== null) headers['Content-Type'] = 'application/json';
    if (opts.session) Object.assign(headers, this.setup.headers(opts.session, step, endpoint));
    if (endpoint.idempotencyKey && config.sendIdempotencyKey !== false) headers['Idempotency-Key'] = uuidV4();
    if (config.sendTraceHeaders !== false) {
      headers['X-Request-Id'] = requestId;
      headers['X-Run-Id'] = runId;
    }
    return Object.assign(headers, opts.headers || {});
  }

  // Returns (and caches) k6's marker for a list of expected statuses.
  private markExpected(expected: number[]): ReturnType<typeof http.expectedStatuses> {
    const key = expected.join(',');
    let marker = this.statusMarkers.get(key);
    if (!marker) {
      marker = http.expectedStatuses(...expected);
      this.statusMarkers.set(key, marker);
    }
    return marker;
  }
}
