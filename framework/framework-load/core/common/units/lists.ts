// Parsing comma-separated lists from the command line and environment.

/** "2,31" -> [2, 31]. */
export function parseIdList(text: unknown): number[] {
  return String(text || '')
    .split(',')
    .map((x) => x.trim())
    .filter(Boolean)
    .map(Number);
}

/** "a,b" -> ["a", "b"]. */
export function parseNameList(text: unknown): string[] {
  return String(text || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}
