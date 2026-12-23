// Generic telemetry privacy rules shared by k6 emitters and Node parsers. PURE: no runtime-specific imports.

const BLOCKED_KEY =
  /(^|_)(authorization|cookie|password|secret|token|customer|mobile|phone|email|first_name|last_name|full_name|gstin|gst_number|pan|request_body|response_body|header|headers)(_|$)/i;
const MAX_VALUE_CHARS = 4096;

// Rejects metadata field names that could carry credentials, identity or message bodies.
export function assertTelemetryKey(key: string): void {
  if (BLOCKED_KEY.test(key)) throw new Error(`telemetry field "${key}" is forbidden (secret/PII/body/header)`);
}

// Redacts credential- and identity-shaped values in free text; structured business values remain untouched.
export function redactTelemetryText(key: string, value: string): string {
  assertTelemetryKey(key);
  let out = value
    .replace(/\bBearer\s+\S+/gi, 'Bearer [REDACTED]')
    .replace(/\b[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\b/g, '[REDACTED_JWT]')
    .replace(/\b[^\s@]+@[^\s@]+\.[^\s@]+\b/g, '[REDACTED_EMAIL]');
  if (key === 'error_message') out = out.replace(/\b[6-9]\d{9}\b/g, '[REDACTED_PHONE]');
  if (out.length > MAX_VALUE_CHARS) out = `${out.slice(0, MAX_VALUE_CHARS)}…[TRUNCATED]`;
  return out;
}
