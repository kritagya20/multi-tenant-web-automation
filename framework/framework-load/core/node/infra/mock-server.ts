// The shell of an app's offline mock: an in-memory HTTP server that reads the JSON body, hands the request to the app's handler
// and writes the answer. The app owns the routes and the response format; this file owns the plumbing.

import http from 'node:http';

export interface MockRequest {
  method: string;
  url: URL;
  req: http.IncomingMessage;
  body: any;
}

export interface MockResponse {
  status: number;
  body?: unknown;
  headers?: Record<string, string>;
}

/**
 * Starts the mock on a local port. `handle` answers one request; `fail` builds the app's own error answer for a malformed
 * body (400) or a handler that threw (500).
 */
export function startMockServer(
  port: number,
  handle: (request: MockRequest) => MockResponse,
  fail: (status: number, message: string) => MockResponse
): Promise<http.Server> {
  const server = http.createServer((req, res) => {
    let raw = '';
    req.on('data', (chunk) => (raw += chunk));
    req.on('end', () => {
      let body: any = {};
      try {
        body = raw ? JSON.parse(raw) : {};
      } catch {
        body = null;
      }
      let out: MockResponse;
      try {
        out =
          body === null
            ? fail(400, 'malformed JSON')
            : handle({ method: String(req.method), url: new URL(String(req.url), 'http://mock'), req, body });
      } catch (error) {
        out = fail(500, `mock error: ${(error as Error).message}`);
      }
      res.writeHead(out.status, { 'content-type': 'application/json', ...(out.headers || {}) });
      res.end(out.body === undefined ? '' : JSON.stringify(out.body));
    });
  });
  return new Promise((resolve) => server.listen(port, '127.0.0.1', () => resolve(server)));
}

/** The port given as `--port <n>` on a command line, or `fallback`. */
export function portFromArgs(argv: string[], fallback: number): number {
  const at = argv.indexOf('--port');
  return at > 0 ? Number(argv[at + 1]) : fallback;
}
