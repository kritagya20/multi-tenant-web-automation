// Compares what the database holds with what k6 counted: equal PASS, database higher WARN, database lower FAIL.

import type { CheckResult } from '../project/adapter-contract.ts';

/** One reconciliation check: `inDb` rows in the database against `inK6` successes k6 counted. */
export function compareCounts(id: string, label: string, inDb: number, inK6: number): CheckResult {
  if (inDb === inK6) return { id, status: 'PASS', message: `${label}: DB ${inDb} = k6 ${inK6}` };
  if (inDb > inK6)
    return {
      id,
      status: 'WARN',
      message: `${label}: DB ${inDb} > k6 ${inK6} - the server committed work whose response the client never got (timeouts/resets). Check the "unexpected response" warnings in k6.log.`,
    };
  return {
    id,
    status: 'FAIL',
    message: `${label}: DB ${inDb} < k6 ${inK6} - the API reported success for work that is not in the database.`,
  };
}
