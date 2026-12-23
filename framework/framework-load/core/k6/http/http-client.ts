// The ONLY place that sends HTTP (standard S1). HttpClient.call() sends one request, batch() simultaneous ones, both with counting, telemetry and failure sampling.

import http from 'k6/http';
import { currentFlow, DEFAULT_DETAIL_LIMIT, log, STEPS_LOGGED } from '../logging/log.ts';
import { recordCall } from '../logging/trail.ts';
import { CORE } from '../reporting/core-metrics.ts';
import { emitRequestTrace } from '../reporting/telemetry.ts';
import { correlationIdOf, describeError, parseJson, readField } from './response-parsing.ts';
import { RequestBuilder } from './request-builder.ts';
import type { BatchItem, CallOpts, CallResult, HttpResponse, HttpSetup, Prepared } from './http-types.ts';

// Removes the host and query values while retaining the actual route ids and query key names.
function reportPath(url: string): string {
  return url.replace(/^https?:\/\/[^/]+/, '').replace(/([?&][^=&]+)=([^&]*)/g, '$1=<redacted>');
}

// Returns a finite response timing, or zero when k6 did not provide one.
function timing(value: unknown): number {
  return typeof value === 'number' && Number.isFinite(value) ? value : 0;
}

/**
 * The HTTP client of an app. `Step` is the app's union of step names, so a misspelled step fails the type check and not
 * the run. The k6 entry creates one and hands it to the app's request classes.
 */
export class HttpClient<Step extends string = string> {
  private readonly setup: HttpSetup;
  private readonly requests: RequestBuilder;
  private readonly warningLimit: number;
  private warnings = 0;

  constructor(setup: HttpSetup) {
    this.setup = setup;
    this.requests = new RequestBuilder(setup);
    this.warningLimit = setup.config.logUnexpectedPerVu ?? DEFAULT_DETAIL_LIMIT;
  }

  /** Sends ONE request for a catalog step and returns its result; `Data` is the type of the envelope's `data` field. */
  call<Data = unknown>(step: Step, opts: CallOpts = {}): CallResult<Data> {
    const prepared = this.requests.prepare(step, opts);
    const startedMs = Date.now();
    const response = http.request(prepared.method, prepared.url, prepared.body, prepared.params);
    return this.record<Data>(prepared, response, startedMs, Date.now());
  }

  /** Sends several requests at the same instant: the files of a page, or a race. */
  batch<Data = unknown>(items: BatchItem<Step>[]): CallResult<Data>[] {
    const prepared = items.map((item) => this.requests.prepare(item.step, item.opts));
    const startedMs = Date.now();
    const responses = http.batch(prepared.map(({ method, url, body, params }) => ({ method, url, body, params })));
    const finishedMs = Date.now();
    return prepared.map((request, i) => this.record<Data>(request, responses[i] as HttpResponse, startedMs, finishedMs));
  }

  // Counts a response, emits telemetry, logs it, runs the project hook and packages it as a CallResult.
  private record<Data>(prepared: Prepared, res: HttpResponse, startedMs: number, finishedMs: number): CallResult<Data> {
    const json = parseJson(res);
    const ok = prepared.expected.includes(res.status);
    const route = reportPath(prepared.url);
    CORE.unexpectedResponse.add(!ok, { step: prepared.step });
    this.trace(prepared, res, json, ok, route, startedMs, finishedMs);
    this.logCall(prepared, res, json, ok, route);
    if (this.setup.onResponse) this.setup.onResponse(prepared.step, res.status, json, currentFlow());
    return {
      res,
      status: res.status,
      ok,
      json,
      data: readField(json, 'data') as Data,
      requestId: prepared.requestId,
      startedAt: new Date(startedMs).toISOString(),
      finishedAt: new Date(finishedMs).toISOString(),
      responseTimeMs: timing(res.timings && res.timings.duration),
    };
  }

  // Emits the one canonical request trace point after the response has completed.
  private trace(
    prepared: Prepared,
    res: HttpResponse,
    json: unknown,
    ok: boolean,
    route: string,
    startedMs: number,
    finishedMs: number
  ): void {
    const timings = res.timings;
    emitRequestTrace({
      ...prepared.traceContext,
      request_id: prepared.requestId,
      correlation_id: correlationIdOf(json) || '-',
      flow: currentFlow(),
      step: prepared.step,
      service: prepared.service,
      method: prepared.method,
      route: prepared.route,
      actual_path: route,
      status: res.status,
      expected: ok,
      expected_statuses: prepared.expected,
      started_at_ms: startedMs,
      finished_at_ms: finishedMs,
      wall_time_ms: finishedMs - startedMs,
      response_time_ms: timing(timings && timings.duration),
      blocked_ms: timing(timings && timings.blocked),
      connecting_ms: timing(timings && timings.connecting),
      tls_ms: timing(timings && timings.tls_handshaking),
      sending_ms: timing(timings && timings.sending),
      waiting_ms: timing(timings && timings.waiting),
      receiving_ms: timing(timings && timings.receiving),
      error_code: res.error_code || 0,
      error_message: ok ? '' : describeError(json, res),
    });
  }

  // Logs one call the same way for every step (steps mode) and records it in the iteration trail: the framework does this, flows do not.
  private logCall(prepared: Prepared, res: HttpResponse, json: unknown, ok: boolean, route: string): void {
    const ms = Math.round(timing(res.timings && res.timings.duration));
    const dataId = readField(readField(json, 'data'), 'id');
    const id = typeof dataId === 'number' ? dataId : undefined;
    const { step, method, expected, requestId } = prepared;
    recordCall({
      step,
      status: res.status,
      ms,
      id,
      context: prepared.traceContext,
      where: prepared.where,
      failure: ok
        ? undefined
        : { method, path: route, expected, cid: correlationIdOf(json) || '-', rid: requestId, message: describeError(json, res) },
    });
    if (!ok) this.warnUnexpected(prepared, res, json, route);
    else if (STEPS_LOGGED) log.info(`${step}  ${method} ${route}  ${res.status}  ${ms}ms${id === undefined ? '' : `  id=${id}`}`);
  }

  // Logs one warning for an unexpected response, with the server cid and our request id. The logger redacts the message
  // (tokens, emails, phone numbers) because this line goes to k6.log and from there into run.json and report.html.
  // In quiet mode only the first logUnexpectedPerVu of them are printed; steps mode prints all.
  private warnUnexpected(prepared: Prepared, res: HttpResponse, json: unknown, route: string): void {
    if (!STEPS_LOGGED && this.warnings >= this.warningLimit) return;
    this.warnings += 1;
    log.warn(
      `unexpected response  step=${prepared.step} ${prepared.method} ${route} status=${res.status} expected=${prepared.expected.join('/')} ` +
        `cid=${correlationIdOf(json) || '-'} rid=${prepared.requestId} :: ${describeError(json, res)}`
    );
  }
}
