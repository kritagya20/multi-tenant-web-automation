// Fingerprints of texts and files, used to detect changed docs and configs.

import fs from 'node:fs';
import crypto from 'node:crypto';

// Fingerprint of a text (line endings normalised) used to detect changed docs and configs.
export function sha256(text: string): string {
  return crypto.createHash('sha256').update(text.replace(/\r\n/g, '\n')).digest('hex');
}

// Fingerprint of a file, or null when the file does not exist.
export function sha256File(file: string): string | null {
  return fs.existsSync(file) ? sha256(fs.readFileSync(file, 'utf8')) : null;
}
