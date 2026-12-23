// Money helpers. JS numbers are IEEE doubles, so money is compared in integer hundredths (J8). PURE (S3).

// Converts text or a number (commas allowed) to a number; NaN when empty.
export function toNumber(value: unknown): number {
  if (value === null || value === undefined || value === '') return NaN;
  return typeof value === 'number' ? value : Number(String(value).replace(/,/g, ''));
}

/** Equal at 2 decimal places. */
export function sameMoney(a: unknown, b: unknown): boolean {
  return Math.round(toNumber(a) * 100) === Math.round(toNumber(b) * 100);
}
