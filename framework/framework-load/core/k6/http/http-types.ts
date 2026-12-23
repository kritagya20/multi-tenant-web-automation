// Shapes of an HTTP call: its options, its result, the project setup it needs and a prepared request.

import type { Params, RefinedResponse, ResponseType } from 'k6/http';
import type { Endpoint } from '../../common/contracts/project-definition.ts';
import type { HttpConfig } from '../../common/contracts/profile.ts';

export type HttpResponse = RefinedResponse<ResponseType | undefined>;

export interface CallOpts {
  session?: unknown;
  params?: Record<string, string | number>;
  query?: Record<string, string | number | undefined>;
  body?: unknown;
  expected?: number[];
  headers?: Record<string, string>;
}

/** One request of a batch. */
export interface BatchItem<Step extends string = string> {
  step: Step;
  opts: CallOpts;
}

export interface CallResult<Data = unknown> {
  res: HttpResponse;
  status: number;
  ok: boolean;
  /** The parsed body, null when it is not JSON. */
  json: unknown;
  /** The `data` field of the body (undefined when there is none), as the caller typed it: nothing checks the shape. */
  data: Data;
  requestId: string;
  startedAt: string;
  finishedAt: string;
  responseTimeMs: number;
}

export interface HttpSetup {
  endpoints: Record<string, Endpoint>;
  baseUrls: Record<string, string>;
  runId: string;
  config: HttpConfig;
  /** Session -> headers (auth). Called for every request that carries a session. */
  headers: (session: unknown, step: string, endpoint: Endpoint) => Record<string, string>;
  /** Project hook after every response (e.g. count gate redirects, token revocations). */
  onResponse?: (step: string, status: number, json: unknown, flow: string) => void;
  /** Safe project-neutral dimensions for reporting (e.g. partition and worker labels; never credentials or PII). */
  traceContext?: (session: unknown) => Record<string, string | number | boolean | null | undefined>;
  /** How a session reads in a log line, short and without credentials (for example "s9001/t1"). Without it the log joins the trace context values. */
  logWhere?: (session: unknown) => string;
}

export interface Prepared {
  step: string;
  service: string;
  route: string;
  method: string;
  url: string;
  body: string | null;
  params: Params;
  expected: number[];
  requestId: string;
  traceContext: Record<string, string | number | boolean | null | undefined>;
  /** The log label of the session that sends the request, or empty. */
  where: string;
}
