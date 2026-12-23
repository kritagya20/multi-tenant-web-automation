// Checks that an answer really is the file that was asked for. The status is not enough: the preview server answers a missing
// script with the home page and status 200.

import type { CallResult } from '../../../../../../../framework/framework-load/core/k6/http/http-types.ts';
import { verify } from '../../../../../../../framework/framework-load/core/k6/flow/verify.ts';
import type { SiteFile } from '../../definition/site-files.ts';

// What is wrong with one answer, or null.
function findProblem(result: CallResult, file: SiteFile): string | null {
  if (!result.ok) return `${file.name}: status ${result.status}`;
  const contentType = result.res.headers['Content-Type'] || 'none';
  if (!contentType.startsWith(file.contentType)) return `${file.name}: content type ${contentType}`;
  const characters = String(result.res.body || '').length;
  if (characters !== file.characters) return `${file.name}: ${characters} of ${file.characters} characters`;
  return null;
}

/** True when every answer is the complete text file the build has. */
export function checkComplete(label: string, results: CallResult[], files: SiteFile[]): boolean {
  const problems = results.map((result, i) => findProblem(result, files[i] as SiteFile)).filter((problem) => problem !== null);
  return verify(label, problems, (found) => found.length === 0);
}

/** True when the answer is the complete binary file: k6 decodes the body as text, so its size comes from the header. */
export function checkBinaryComplete(label: string, result: CallResult, file: SiteFile): boolean {
  const seen = `${result.status} ${result.res.headers['Content-Type']} ${result.res.headers['Content-Length']} bytes`;
  return verify(label, seen, (value) => value === `200 ${file.contentType} ${file.bytes} bytes`);
}

/** True when the server confirmed every cached copy without sending it again. */
export function checkStillCurrent(label: string, results: CallResult[]): boolean {
  const statuses = results.map((result) => result.status);
  return verify(label, statuses, (seen) => seen.every((status) => status === 304));
}
