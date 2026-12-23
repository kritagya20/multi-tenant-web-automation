// Rules S1-S5b: who may import or call what (one HTTP client, one metrics file, pure modules, no sleep, no remote code, no inline import).

import { rel } from '../../infra/file-walk.ts';
import { ruleResult } from '../standards-context.ts';
import type { StandardsContext } from '../standards-context.ts';
import { grep } from '../source-scan.ts';
import type { RuleResult } from '../source-scan.ts';

// Files that run inside k6 may only reach the network through the core HTTP client folder.
const HTTP_CLIENT_PREFIX = 'core/k6/http';
const FLOW_RUNNER = 'core/k6/flow/think-time.ts';
const CORE_METRICS = 'core/k6/reporting/core-metrics.ts';

// Runs S1-S5 over the scanned files.
export function importRules(c: StandardsContext): RuleResult[] {
  const k6Side = c.scanned.filter(
    (f) => !rel(f).startsWith(HTTP_CLIENT_PREFIX) && !rel(f).includes('/mock/') && !rel(f).includes('/node/')
  );
  const metricOk = new Set([CORE_METRICS, ...c.spec.metricFiles]);
  const pure = [...c.under('core/common/'), ...c.scanned.filter((f) => c.spec.pureFolders.some((p) => rel(f).startsWith(p)))];
  const sleepOk = new Set([FLOW_RUNNER, ...c.spec.sleepFiles]);
  return [
    ruleResult('S1', 'only the core HTTP client imports k6/http or calls http.* (k6 code)', [
      ...grep(k6Side, /from\s+['"]k6\/http['"]/),
      ...grep(k6Side, /\bhttp\.(request|get|post|put|patch|del|batch|asyncRequest)\s*\(/, true),
    ]),
    ruleResult(
      'S2',
      'k6 metrics are constructed only in core/k6/reporting/core-metrics.ts and the project metrics file',
      grep(
        c.scanned.filter((f) => !metricOk.has(rel(f))),
        /\bnew\s+(Counter|Rate|Trend|Gauge)\s*\(/,
        true
      )
    ),
    ruleResult('S3', `pure modules (${pure.length}) import no k6/* and no node:*`, grep(pure, /from\s+['"](k6|node:)/)),
    ruleResult(
      'S4',
      'sleep() only in the flow runner think-time file',
      grep(
        k6Side.filter((f) => !sleepOk.has(rel(f))),
        /\bsleep\s*\(/,
        true
      )
    ),
    ruleResult('S5', 'no remote (http/https) imports', grep(c.scanned, /(from|import)\s*\(?\s*['"]https?:\/\//)),
    ruleResult(
      'S5b',
      'no inline import(...): every import is a static import at the top of the file',
      grep(c.scanned, /(^|[^\w.$])import\s*\(/, true)
    ),
  ];
}
