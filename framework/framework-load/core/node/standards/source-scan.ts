// Helpers for the coding-standard rules: read sources, ignore comments and strings, find matching lines.

import fs from 'node:fs';
import { rel } from '../infra/file-walk.ts';

export interface RuleResult {
  id: string;
  level: 'PASS' | 'WARN' | 'FAIL';
  msg: string;
  hits: string[];
}

/** Blanks comments and string/template literals (keeps line numbers) so code rules do not hit text. */
export function codeOnly(text: string): string {
  let out = '';
  let i = 0;
  const n = text.length;
  while (i < n) {
    const c = text[i];
    const d = text[i + 1];
    if (c === '/' && d === '/') {
      while (i < n && text[i] !== '\n') i++;
    } else if (c === '/' && d === '*') {
      i += 2;
      while (i < n && !(text[i] === '*' && text[i + 1] === '/')) out += text[i++] === '\n' ? '\n' : '';
      i += 2;
    } else if (c === "'" || c === '"' || c === '`') {
      out += c;
      i++;
      while (i < n && text[i] !== c) {
        if (text[i] === '\\') i++;
        if (text[i] === '\n') out += '\n';
        i++;
      }
      out += c;
      i++;
    } else {
      out += c;
      i++;
    }
  }
  return out;
}

// Reads a source file as text.
export const read = (f: string) => fs.readFileSync(f, 'utf8');

// Returns file:line for every line matching a pattern (optionally ignoring comments and strings).
export function grep(files: string[], re: RegExp, code = false): string[] {
  const hits: string[] = [];
  for (const f of files) {
    const lines = (code ? codeOnly(read(f)) : read(f)).split(/\r?\n/);
    lines.forEach((line, i) => {
      if (re.test(line)) hits.push(`${rel(f)}:${i + 1}`);
    });
  }
  return hits;
}
