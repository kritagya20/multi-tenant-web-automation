// Rules S11-S13: the project's flow and step vocabularies agree (workload, registry, k6 entry, flow modules, endpoint catalog).

import fs from 'node:fs';
import path from 'node:path';
import { rel } from '../../infra/file-walk.ts';
import { ROOT } from '../../infra/repo-root.ts';
import { listProfiles, loadProfile } from '../../project/run-context.ts';
import { ruleResult } from '../standards-context.ts';
import type { StandardsContext } from '../standards-context.ts';
import type { RuleResult } from '../source-scan.ts';

// The flow a class runs: CancelOrderFlow -> cancelOrder.
function flowOfClass(className: string): string {
  return className.charAt(0).toLowerCase() + className.slice(1);
}

// S11: every flow is declared in the workload, the registry and the k6 entry, and has a class that extends BaseFlow.
function flowVocabulary(c: StandardsContext): RuleResult {
  const entry = fs.readFileSync(path.join(ROOT, c.spec.k6Entry), 'utf8');
  const started = new Set<string>();
  const problems: string[] = [];
  for (const m of entry.matchAll(/^export const (\w+) = new (\w+)Flow\(/gm)) {
    started.add(m[1] as string);
    if (flowOfClass(m[2] as string) !== m[1]) problems.push(`${c.spec.k6Entry} exports ${m[2]}Flow as "${m[1]}"`);
  }
  const classes = new Set<string>();
  for (const f of c.under(`${c.spec.flowsDir}/`))
    for (const m of fs.readFileSync(f, 'utf8').matchAll(/^export class (\w+)Flow extends /gm)) classes.add(flowOfClass(m[1] as string));
  const registry = new Set(Object.keys(c.def.flows));
  const workload = new Set(c.adapter.workload.allFlows);
  for (const f of workload) {
    if (!registry.has(f)) problems.push(`workload flow "${f}" is not in the project flow registry`);
    if (!started.has(f)) problems.push(`workload flow "${f}" is not exported by ${c.spec.k6Entry}`);
    if (!classes.has(f)) problems.push(`workload flow "${f}" has no exported ...Flow class in ${c.spec.flowsDir}`);
  }
  for (const f of registry) if (!workload.has(f)) problems.push(`registry flow "${f}" is not in the workload's allFlows`);
  for (const f of started) if (!workload.has(f)) problems.push(`${c.spec.k6Entry} exports "${f}" which is not a workload flow`);
  return ruleResult('S11', 'flow names agree across workload, registry, the k6 entry and flow classes', problems);
}

// S12: catalog steps without a p95 pass mark (visibility only).
function stepThresholds(c: StandardsContext): RuleResult {
  // A step counts as covered when any profile of the app gives it a p95 pass mark
  const withThreshold = new Set<string>();
  for (const name of listProfiles(c.adapter))
    for (const step of Object.keys(loadProfile(c.adapter, name).thresholds?.stepP95Ms || {})) withThreshold.add(step);
  const without = Object.keys(c.def.steps)
    .filter((s) => !withThreshold.has(s))
    .sort()
    .map((s) => `step "${s}"`);
  return ruleResult('S12', 'every catalog step has a p95 threshold (WARN lists the ones without)', without, 'WARN');
}

// S13: request builders and flows send only catalog steps; every catalog step is sent somewhere.
function catalogUsage(c: StandardsContext): RuleResult[] {
  const used = new Set<string>();
  const unknown: string[] = [];
  for (const f of [...c.apiFiles, ...c.under(`${c.spec.flowsDir}/`)]) {
    fs.readFileSync(f, 'utf8')
      .split(/\r?\n/)
      .forEach((line, i) => {
        for (const m of line.matchAll(/\b(?:call(?:<\w+>)?\(|step:)\s*'(\w+)'/g)) {
          used.add(m[1] as string);
          if (!c.def.steps[m[1] as string]) unknown.push(`${rel(f)}:${i + 1} step "${m[1]}" is not in the endpoint catalog`);
        }
      });
  }
  const unused = Object.keys(c.def.steps)
    .filter((s) => !used.has(s))
    .map((s) => `step "${s}"`);
  return [
    ruleResult('S13', 'request builders send only catalog steps', unknown),
    ruleResult('S13w', 'every catalog step is sent by some request builder (WARN lists unused ones)', unused, 'WARN'),
  ];
}

// Runs S11-S13.
export function registryRules(c: StandardsContext): RuleResult[] {
  return [flowVocabulary(c), stepThresholds(c), ...catalogUsage(c)];
}
