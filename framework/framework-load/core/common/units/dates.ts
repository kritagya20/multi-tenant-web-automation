// Calendar dates in a fixed UTC offset (the app's business time zone).

/** Calendar date (YYYY-MM-DD) of an ISO timestamp in a fixed UTC offset. */
export function localDate(iso: string | null | undefined, offsetMinutes: number): string | null {
  const t = Date.parse(String(iso));
  if (Number.isNaN(t)) return null;
  return new Date(t + offsetMinutes * 60000).toISOString().slice(0, 10);
}

// Today's calendar date (YYYY-MM-DD) in a fixed UTC offset (the app's business time zone).
export function todayLocal(offsetMinutes: number): string {
  return new Date(Date.now() + offsetMinutes * 60000).toISOString().slice(0, 10);
}
