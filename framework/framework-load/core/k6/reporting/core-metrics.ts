// Core k6 metrics: the vocabulary every project shares. App-specific metrics live in the app's load folder (tenants/<t>/src/load/<a>/k6, or tenants/<t>/<t>-<a>/src/load/k6).
// Metric constructors are allowed only in these two kinds of files (standard S2).
import { Counter, Rate, Trend } from 'k6/metrics';

export const CORE = {
  /** true when a response status was NOT in the step's expected list (5xx, timeouts, redirects, wrong 4xx) */
  unexpectedResponse: new Rate('unexpected_response'),
  /** one sample per flow iteration (tag: flow) */
  flowSuccess: new Rate('flow_success'),
  /** tags: flow, reason */
  flowFailure: new Counter('flow_failure'),
  /** a consumable slice ran out: the data pool was too small. Never reuse units instead. */
  poolExhausted: new Counter('pool_exhausted'),
  /** business rejections a flow deliberately provokes and expects (tag: reason) */
  expectedRejection: new Counter('expected_rejection'),
  /** one point per HTTP response; high-cardinality context is metadata, never tags */
  requestTrace: new Trend('perf_request_trace', true),
  /** generic project event envelope; event names and business fields remain project-owned */
  businessEvent: new Counter('perf_business_event'),
};
