// Escapes text for safe HTML/XML (report content can contain attack payloads).

// Escapes text for safe HTML/XML (report content can contain attack payloads).
export const esc = (v: unknown): string =>
  String(v === null || v === undefined ? '' : v).replace(
    /[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c] as string
  );
