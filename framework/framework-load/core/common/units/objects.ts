// Small object checks shared by validators.

// True for a plain { } object (not an array, not null).
export function isPlainObject(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === 'object' && !Array.isArray(value);
}
