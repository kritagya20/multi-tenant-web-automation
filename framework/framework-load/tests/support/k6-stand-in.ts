// The parts of k6 the engine uses, recorded instead of run: requests sent, metric samples and sleeps.

export interface SentRequest {
  method: string;
  url: string;
  body: string | null;
  params: { headers: Record<string, string>; tags: Record<string, string>; timeout: string };
}

interface Sample {
  metric: string;
  value: unknown;
  tags: Record<string, string>;
}

export const recorded = { requests: [] as SentRequest[], samples: [] as Sample[], sleeps: [] as number[] };

/** The answer to the next requests; a test replaces it. */
export const server = { answer: (_request: SentRequest): { status: number; body: string } => ({ status: 200, body: '' }) };

/** Forgets everything recorded so far. */
export function resetK6(): void {
  recorded.requests.length = 0;
  recorded.samples.length = 0;
  recorded.sleeps.length = 0;
}

/** The samples of one metric. */
export function samplesOf(metric: string): Sample[] {
  return recorded.samples.filter((sample) => sample.metric === metric);
}

// Records a request and answers it.
function send(request: SentRequest) {
  recorded.requests.push(request);
  return { ...server.answer(request), headers: {}, timings: { duration: 12 }, error: '', error_code: 0 };
}

class Metric {
  private readonly name: string;
  constructor(name: string) {
    this.name = name;
  }
  add(value: unknown, tags: Record<string, string> = {}): void {
    recorded.samples.push({ metric: this.name, value, tags });
  }
}
export { Metric as Counter, Metric as Rate, Metric as Trend };

export const sleep = (seconds: number) => recorded.sleeps.push(seconds);
export const check = (value: unknown, checks: Record<string, (value: unknown) => boolean>) =>
  Object.values(checks).every((predicate) => predicate(value));

// The default export serves both k6/http and k6/execution
export default {
  request: (method: string, url: string, body: string | null, params: SentRequest['params']) => send({ method, url, body, params }),
  batch: (requests: SentRequest[]) => requests.map(send),
  expectedStatuses: (...statuses: number[]) => ({ statuses }),
  vu: { idInTest: 2, metrics: { metadata: {} } },
  scenario: { name: 'test', iterationInTest: 0 },
  instance: { currentTestRunDuration: 0, iterationsCompleted: 0, vusActive: 1 },
};
