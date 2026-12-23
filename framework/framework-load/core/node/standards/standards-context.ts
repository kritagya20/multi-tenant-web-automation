// What every coding-standard rule needs: the adapter's declarations and the lists of source files to scan (core and the
// app's load folder).

import path from 'node:path';
import type { ProjectDefinition } from '../../common/contracts/project-definition.ts';
import { rel, walk } from '../infra/file-walk.ts';
import { ROOT } from '../infra/repo-root.ts';
import type { NodeAdapter, StandardsSpec } from '../project/adapter-contract.ts';
import type { RuleResult } from './source-scan.ts';

export interface StandardsContext {
  adapter: NodeAdapter;
  def: ProjectDefinition;
  spec: StandardsSpec;
  /** Files scanned by pattern rules (the rule files themselves are excluded: their patterns would match themselves). */
  scanned: string[];
  /** Every source file, including the rule files (used by rules that do not search patterns). */
  everything: string[];
  /** Request-builder files of the project. */
  apiFiles: string[];
  /** Scanned files whose repo-relative path starts with a prefix. */
  under(prefix: string): string[];
}

const RULE_FOLDER = 'core/node/standards/rules/';

// True for TypeScript/JavaScript source files.
const isSource = (name: string) => /\.(ts|js|mjs)$/.test(name) && !name.endsWith('.d.ts');

// Builds the context once per standards run.
export function buildStandardsContext(adapter: NodeAdapter): StandardsContext {
  const everything = [...walk(path.join(ROOT, 'core'), isSource), ...walk(adapter.dir, isSource)];
  const scanned = everything.filter((f) => !rel(f).startsWith(RULE_FOLDER));
  // Scanned files whose repo-relative path starts with a prefix.
  const under = (prefix: string) => scanned.filter((f) => rel(f).startsWith(prefix));
  return {
    adapter,
    def: adapter.definition,
    spec: adapter.standards,
    scanned,
    everything,
    apiFiles: under(`${adapter.standards.apiDir}/`),
    under,
  };
}

// Builds one rule result: PASS when there are no hits, otherwise the given level (FAIL or WARN).
export function ruleResult(id: string, msg: string, hits: string[], level: 'FAIL' | 'WARN' = 'FAIL'): RuleResult {
  return { id, level: hits.length ? level : 'PASS', msg, hits };
}
