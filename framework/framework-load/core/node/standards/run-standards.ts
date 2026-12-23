// Checks the coding rules over core/ and the project and returns one result per rule. The rules live in rules/.

import type { NodeAdapter } from '../project/adapter-contract.ts';
import { hygieneRules } from './rules/hygiene-rules.ts';
import { importRules } from './rules/import-rules.ts';
import { loggingRules } from './rules/logging-rules.ts';
import { namingRules } from './rules/naming-rules.ts';
import { registryRules } from './rules/registry-rules.ts';
import { buildStandardsContext } from './standards-context.ts';
import type { RuleResult } from './source-scan.ts';

// Runs every rule group and returns their results in rule order.
export function checkStandards(adapter: NodeAdapter): RuleResult[] {
  const context = buildStandardsContext(adapter);
  return [...importRules(context), ...hygieneRules(context), ...registryRules(context), ...namingRules(context), ...loggingRules(context)];
}
