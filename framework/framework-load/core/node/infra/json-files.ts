// Reading and (atomically) writing JSON and text files.

import fs from 'node:fs';
import path from 'node:path';
import { ROOT } from './repo-root.ts';

// Reads a JSON file (stripping a Windows BOM); throws naming the file on any problem.
export function readJsonFile<T = any>(file: string): T {
  const full = path.isAbsolute(file) ? file : path.join(ROOT, file);
  if (!fs.existsSync(full)) throw new Error(`Missing ${path.relative(ROOT, full)}`);
  try {
    // Strip a UTF-8 BOM: Windows PowerShell 5.1 writes one with -Encoding UTF8.
    return JSON.parse(fs.readFileSync(full, 'utf8').replace(/^\uFEFF/, '')) as T;
  } catch (e) {
    throw new Error(`${path.relative(ROOT, full)} is not valid JSON: ${(e as Error).message}`);
  }
}

/** Atomic write (tmp + rename) so a crash never leaves half a file. */
export function writeJsonFile(file: string, value: unknown): void {
  const full = path.isAbsolute(file) ? file : path.join(ROOT, file);
  fs.mkdirSync(path.dirname(full), { recursive: true });
  const tmp = `${full}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(value, null, 2));
  fs.renameSync(tmp, full);
}

// Writes a text file, creating its folder when needed.
export function writeTextFile(file: string, text: string): void {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
}
