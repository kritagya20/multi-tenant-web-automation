// Absolute path of the repository root, the base for every repo-relative path.

import path from 'node:path';

export const ROOT = path.resolve(import.meta.dirname, '..', '..', '..');
