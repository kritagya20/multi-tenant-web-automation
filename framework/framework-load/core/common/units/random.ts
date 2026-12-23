// Random ids and picks. For mix and think time only; unique data must come from k6 iteration ids.

// Small helpers with no runtime dependency. PURE (S3). Randomness here is for mix and think time only;
// unique values must come from k6 iteration/VU ids.

// Returns a random UUID (used for request ids and idempotency keys).
export function uuidV4(): string {
  const c = (globalThis as { crypto?: { randomUUID?: () => string } }).crypto;
  if (c && typeof c.randomUUID === 'function') return c.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (ch) => {
    const r = (Math.random() * 16) | 0;
    const v = ch === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

// Random decimal between min and max (for think time and mix only).
export function randomBetween(min: number, max: number): number {
  return min + Math.random() * (max - min);
}

// Random whole number between min and max, both included.
export function randomInt(min: number, max: number): number {
  return Math.floor(randomBetween(min, max + 1));
}

// Returns one random element of a list.
export function pick<T>(list: readonly T[]): T {
  return list[Math.floor(Math.random() * list.length)] as T;
}
