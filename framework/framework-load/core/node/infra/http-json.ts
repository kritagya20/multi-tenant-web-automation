// A plain JSON POST for the Node side (seeding, logins of tools), without following redirects so a gate answer stays visible.

import { randomUUID } from 'node:crypto';

export interface FetchResult {
  status: number;
  json: any;
  requestId: string;
}

/** POSTs JSON without following redirects; returns status, parsed body (null when it is not JSON) and our request id. */
export async function postJson(url: string, body: unknown, headers: Record<string, string> = {}): Promise<FetchResult> {
  const requestId = randomUUID();
  const res = await fetch(url, {
    method: 'POST',
    redirect: 'manual',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json', 'X-Request-Id': requestId, ...headers },
    body: JSON.stringify(body),
  });
  let json: any = null;
  try {
    json = await res.json();
  } catch {
    json = null;
  }
  return { status: res.status, json, requestId };
}
