// Duration parsing for k6-style strings ("30s", "5m", "1h30m"). PURE (S3).

// Converts a k6-style duration such as 1h30m into seconds; throws on garbage.
export function parseDurationSeconds(text: unknown): number {
  if (typeof text !== 'string' || text.trim() === '') {
    throw new Error(`Invalid duration: ${JSON.stringify(text)}`);
  }
  const re = /(\d+(?:\.\d+)?)(h|m|s)/g;
  let total = 0;
  let consumed = '';
  let match: RegExpExecArray | null;
  while ((match = re.exec(text)) !== null) {
    const value = Number(match[1]);
    total += match[2] === 'h' ? value * 3600 : match[2] === 'm' ? value * 60 : value;
    consumed += match[0];
  }
  if (consumed !== text.replace(/\s+/g, '')) {
    throw new Error(`Invalid duration: ${JSON.stringify(text)} (use forms like 30s, 5m, 2h, 1h30m)`);
  }
  return total;
}

// Formats seconds as a k6 duration string such as 90s.
export function formatSeconds(seconds: number): string {
  return `${Math.max(0, Math.round(seconds))}s`;
}
