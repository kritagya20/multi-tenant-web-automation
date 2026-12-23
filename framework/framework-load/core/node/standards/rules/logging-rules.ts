// Rule S18: k6 code writes logs only through the k6 logger, so every line has the same shape and the same redaction.

import { rel } from '../../infra/file-walk.ts';
import { ruleResult } from '../standards-context.ts';
import type { StandardsContext } from '../standards-context.ts';
import { grep } from '../source-scan.ts';
import type { RuleResult } from '../source-scan.ts';

/** The one file allowed to call console.*: it is the logger. */
const LOGGER_FILE = 'core/k6/logging/log.ts';

// S18: no console.* in core/k6 (except the logger) nor in the app's k6/ and flows/ folders.
export function loggingRules(c: StandardsContext): RuleResult[] {
  const appPrefix = `${rel(c.adapter.dir)}/`;
  const files = c.scanned.filter((file) => {
    const path = rel(file);
    return (
      (path.startsWith('core/k6/') && path !== LOGGER_FILE) || path.startsWith(`${appPrefix}k6/`) || path.startsWith(`${appPrefix}flows/`)
    );
  });
  return [
    ruleResult(
      'S18',
      'k6 code logs through core/k6/logging/log.ts (log.info, log.warn, ...), never console.*',
      grep(files, /\bconsole\./, true)
    ),
  ];
}
