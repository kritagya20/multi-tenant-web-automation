// Rules S15-S17: names say what a thing is (file suffix by role, no one- or two-letter names, a step is the snake_case of its request method).

import path from 'node:path';
import { rel } from '../../infra/file-walk.ts';
import { ruleResult } from '../standards-context.ts';
import type { StandardsContext } from '../standards-context.ts';
import { codeOnly, read } from '../source-scan.ts';
import type { RuleResult } from '../source-scan.ts';

/** The folders of an app whose names a contributor reads and writes (the offline mock and the Node tooling are not covered yet). */
const NAMED_FOLDERS = ['flows/', 'k6/', 'definition/'];

/** Names of one or two letters that stay allowed: a loop index, an id and a success flag. */
const SHORT_NAMES_ALLOWED = new Set(['i', 'id', 'ok']);

// S15: request classes end in .requests.ts, flows in .flow.ts (helpers live in flows/shared/).
function fileRoles(c: StandardsContext): RuleResult {
  const hits: string[] = [];
  for (const f of c.apiFiles) {
    const name = path.basename(f);
    if (!/\.requests\.ts$/.test(name)) hits.push(`${rel(f)}:1 request builders end in .requests.ts`);
  }
  const flowsPrefix = `${c.spec.flowsDir}/`;
  for (const f of c.under(flowsPrefix)) {
    const inside = rel(f).slice(flowsPrefix.length);
    if (inside.startsWith('shared/')) continue;
    if (!/\.flow\.ts$/.test(inside)) hits.push(`${rel(f)}:1 flows end in .flow.ts (helpers go to flows/shared/)`);
  }
  return ruleResult('S15', 'files end with their role: *.requests.ts for request builders, *.flow.ts for flows', hits);
}

// Splits a parameter list at the commas that are not inside brackets, braces or angle brackets.
function splitParams(list: string): string[] {
  const parts: string[] = [];
  let depth = 0;
  let current = '';
  for (const ch of list) {
    if ('({[<'.includes(ch)) depth++;
    if (')}]>'.includes(ch)) depth--;
    if (ch === ',' && depth === 0) {
      parts.push(current);
      current = '';
    } else current += ch;
  }
  parts.push(current);
  return parts;
}

// The declared names of one source text (variables, destructured fields, parameters, catch variables) with their line numbers.
function declaredNames(text: string): { name: string; line: number }[] {
  const found: { name: string; line: number }[] = [];
  // The 1-based line number of a character index.
  const lineOf = (index: number) => text.slice(0, index).split('\n').length;
  // Records one declared name with its line.
  const add = (name: string | undefined, index: number) => {
    if (name) found.push({ name, line: lineOf(index) });
  };
  for (const m of text.matchAll(/\b(?:const|let)\s+([A-Za-z_$][\w$]*)\s*[=:;,]/g)) add(m[1], m.index);
  for (const m of text.matchAll(/\b(?:const|let)\s*[{[]([^}\]]*)[}\]]\s*=/g))
    for (const part of m[1]?.split(',') || [])
      add(
        part
          .split(':')
          .pop()
          ?.trim()
          .replace(/\s*=.*$/, ''),
        m.index
      );
  for (const m of text.matchAll(/\bfunction\s*[\w$]*\s*\(([^()]*)\)/g))
    for (const part of splitParams(m[1] || '')) add(/^\s*(?:\.\.\.)?([A-Za-z_$][\w$]*)/.exec(part)?.[1], m.index);
  for (const m of text.matchAll(/\(([^()]*)\)\s*(?::\s*[^=()]+)?=>/g))
    for (const part of splitParams(m[1] || '')) add(/^\s*(?:\.\.\.)?([A-Za-z_$][\w$]*)/.exec(part)?.[1], m.index);
  for (const m of text.matchAll(/(?<![\w$)])([A-Za-z_$][\w$]*)\s*=>/g)) add(m[1], m.index);
  for (const m of text.matchAll(/\bcatch\s*\(\s*([A-Za-z_$][\w$]*)/g)) add(m[1], m.index);
  return found;
}

// S16: no variable, parameter or catch name of one or two letters in the app's load code (i, id and ok are fine).
function shortNames(c: StandardsContext): RuleResult {
  const appPrefix = `${rel(c.adapter.dir)}/`;
  const hits: string[] = [];
  // True when the file is in a folder the rule covers.
  const covered = (file: string) => NAMED_FOLDERS.some((folder) => rel(file).startsWith(appPrefix + folder));
  for (const f of c.scanned.filter(covered))
    for (const { name, line } of declaredNames(codeOnly(read(f))))
      if (name.length <= 2 && !SHORT_NAMES_ALLOWED.has(name) && !name.startsWith('_'))
        hits.push(`${rel(f)}:${line} "${name}" (use a full word)`);
  return ruleResult('S16', 'no one- or two-letter variable, parameter or catch names (i, id and ok are allowed)', hits);
}

// The snake_case of a camelCase name: createDraft -> create_draft.
function snakeCase(name: string): string {
  return name.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase();
}

// S17: the step a request method sends is the snake_case of the method's name.
function stepNames(c: StandardsContext): RuleResult {
  const hits: string[] = [];
  for (const f of c.apiFiles.filter((x) => x.endsWith('.requests.ts'))) {
    let current = '';
    read(f)
      .split(/\r?\n/)
      .forEach((line, index) => {
        const declared = /^ {2}(?:async )?(\w+)(?:<[^(]*>)?\(.*\{$/.exec(line);
        if (declared) current = declared[1] as string;
        const sent = /\b(?:call(?:<\w+>)?\(|step:)\s*'(\w+)'/.exec(line);
        if (sent && current && sent[1] !== snakeCase(current))
          hits.push(`${rel(f)}:${index + 1} ${current} sends step "${sent[1]}" (expected "${snakeCase(current)}")`);
      });
  }
  return ruleResult('S17', 'a request method sends the step named like itself in snake_case (createDraft -> create_draft)', hits);
}

// Runs S15-S17.
export function namingRules(c: StandardsContext): RuleResult[] {
  return [fileRoles(c), shortNames(c), stepNames(c)];
}
