// Reading a response: JSON body, the server correlation id and a short error description.

// Parses a response body as JSON; returns null when the body is empty or not JSON.
export function parseJson(res: { body?: unknown } | null | undefined): unknown {
  if (!res || !res.body) return null;
  try {
    return JSON.parse(String(res.body));
  } catch {
    return null;
  }
}

/** One field of a parsed JSON value; undefined when the value is not an object or has no such field. */
export function readField(json: unknown, name: string): unknown {
  return json && typeof json === 'object' ? (json as Record<string, unknown>)[name] : undefined;
}

/** The server's own correlation id, at the common envelope positions (null when absent). */
export function correlationIdOf(json: unknown): string | null {
  const id = readField(readField(json, 'meta'), 'correlation_id') || readField(json, 'correlation_id');
  return id ? String(id) : null;
}

// Builds a short readable reason from an error response (message, detail, errors or transport error).
export function describeError(json: unknown, res: { error?: string; body?: unknown }): string {
  const message = readField(json, 'message');
  const detail = readField(json, 'detail');
  const errors = readField(json, 'errors');
  const parts: string[] = [];
  if (message) parts.push(String(message));
  if (detail) parts.push(String(detail));
  if (errors) parts.push(JSON.stringify(errors));
  if (parts.length) return parts.join(' | ').slice(0, 400);
  if (res && res.error) return `transport error: ${res.error}`;
  return (res && res.body ? String(res.body) : '').slice(0, 200);
}
