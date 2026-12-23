// perf suite <name>: runs a TestNG-style suite file (one `perf run` per enabled entry, in order) and records the outcome.
// It only SELECTS levels, partitions, flows and options; load numbers stay in the load profile (CONTRIBUTING.md section 11, rule 3).

import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { resolveSuite, runArgs, type ResolvedSuiteRun, type SuiteFile } from '../../../common/planning/resolve-suite.ts';
import { parseNameList } from '../../../common/units/lists.ts';
import type { Ctx } from '../../project/adapter-contract.ts';
import { buildCtx, projectFile } from '../../project/run-context.ts';
import { readJsonFile } from '../../infra/json-files.ts';
import { ROOT } from '../../infra/repo-root.ts';
import { parseArgs, str } from '../../infra/command-line-args.ts';
import { loadReportsRoot, runIdFor } from '../../run/run-id.ts';
import { printPlan } from './plan.ts';

interface SuiteOutcome {
  name: string;
  status: 'PASS' | 'FAIL' | 'INVALID' | 'ERROR' | 'DISABLED' | 'NOT_RUN';
  exitCode: number | null;
  runId: string | null;
  report: string | null;
  command: string;
}

const VERDICT_BY_EXIT: Record<number, SuiteOutcome['status']> = { 0: 'PASS', 1: 'FAIL', 2: 'ERROR', 3: 'INVALID' };

// Runs `perf run` for one entry in a child process (fresh environment per run) through the app's CLI entry and returns its exit code.
function runChild(ctx: Ctx, words: string[]): Promise<number> {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, [path.join(ctx.adapter.dir, 'node', 'perf.ts'), ...words], { cwd: ROOT, stdio: 'inherit' });
    child.on('error', () => resolve(2));
    child.on('close', (code) => resolve(code === null ? 2 : code));
  });
}

// Picks a run id that is not in use yet (two quick runs of the same level within one second must not share a folder).
function freshRunId(ctx: Ctx, run: ResolvedSuiteRun): string {
  const base = runIdFor(run.env, run.level, new Date());
  const reports = loadReportsRoot(ctx.adapter);
  let id = base;
  for (let n = 2; fs.existsSync(path.join(reports, id)); n++) id = `${base}_${n}`;
  return id;
}

// Writes the suite outcome next to the run reports and prints the summary table.
function finishSuite(ctx: Ctx, suiteName: string, startedAt: string, outcomes: SuiteOutcome[]): string {
  const dir = path.join(loadReportsRoot(ctx.adapter), 'suites');
  fs.mkdirSync(dir, { recursive: true });
  const file = path.join(dir, `${runIdFor('suite', suiteName, new Date(startedAt))}.json`);
  fs.writeFileSync(file, JSON.stringify({ suite: suiteName, startedAt, finishedAt: new Date().toISOString(), runs: outcomes }, null, 2));
  console.log(`\n=== Suite ${suiteName}`);
  for (const o of outcomes) console.log(`  ${o.status.padEnd(8)} ${o.name.padEnd(28)} ${o.runId || '-'}${o.report ? `  ${o.report}` : ''}`);
  console.log(`  suite record: ${path.relative(ROOT, file)}`);
  return file;
}

// The suite command: validates the whole suite first, then runs (or with --dry-run, only plans) each enabled entry.
export async function suiteCommand(ctx: Ctx, suiteName?: string): Promise<number> {
  const file = projectFile(ctx.adapter, ctx.adapter.definition.paths.suites);
  if (!fs.existsSync(file)) throw new Error(`no suite file at ${path.relative(ROOT, file)}`);
  const suites = readJsonFile<SuiteFile>(file);
  if (!suiteName) {
    console.log(`Suites in ${path.relative(ROOT, file)}:`);
    for (const [name, s] of Object.entries(suites.suites || {}))
      console.log(`  ${name.padEnd(20)} ${s.runs?.length || 0} run(s)  ${s.description || ''}`);
    return 0;
  }
  const suite = (suites.suites || {})[suiteName];
  // The suite's levels belong to its profile: it must be the profile the command was started with (-Profile)
  if (suite && suite.profile && suite.profile !== ctx.profileName)
    throw new Error(
      `suite "${suiteName}" uses profile ${suite.profile}; start it with -Profile ${suite.profile} (got ${ctx.profileName}).`
    );
  const resolved = resolveSuite(
    suites,
    suiteName,
    { levels: ctx.profile.levels, flows: Object.keys(ctx.adapter.definition.flows) },
    ctx.envName
  );
  const only = parseNameList(str(ctx.args.only));
  const unknownOnly = only.filter((name) => !resolved.runs.some((r) => r.name === name));
  if (unknownOnly.length) resolved.errors.push(`--only names not in the suite: ${unknownOnly.join(', ')}`);
  if (resolved.errors.length) throw new Error(`suite "${suiteName}" is invalid:\n - ${resolved.errors.join('\n - ')}`);
  // --only runs exactly the named entries, even disabled ones; otherwise every enabled entry in order.
  const selected = resolved.runs.filter((r) => (only.length ? only.includes(r.name) : r.enabled));
  const project = { tenant: ctx.adapter.definition.javaExports.tenant, app: ctx.adapter.definition.javaExports.app };
  // perf.ps1 exports the Java config of -Env only, and a run must never fall back to another environment's export
  const otherEnvs = [...new Set(selected.map((r) => r.env).filter((env) => env !== ctx.envName))];
  if (otherEnvs.length)
    throw new Error(
      `suite "${suiteName}" targets env ${otherEnvs.join(', ')}; start it with -Env ${otherEnvs.join(' / ')} (got ${ctx.envName}).`
    );

  // Validate every selected run against fixtures and the planner before any traffic is sent.
  for (const run of selected) {
    const words = runArgs(run, project);
    try {
      const runCtx = await buildCtx(ctx.adapter, parseArgs(words.slice(1)), { needPlan: true });
      if (ctx.args['dry-run']) {
        console.log(`\n--- ${run.name}: perf ${words.join(' ')}`);
        printPlan(runCtx);
      }
    } catch (e) {
      throw new Error(`suite "${suiteName}" run "${run.name}" cannot start: ${(e as Error).message}`);
    }
  }
  if (ctx.args['dry-run']) {
    console.log(`\nDry run: ${selected.length} run(s) validated, nothing sent.`);
    return 0;
  }

  const startedAt = new Date().toISOString();
  const outcomes: SuiteOutcome[] = resolved.runs
    .filter((r) => !only.length || only.includes(r.name))
    .map((r) => ({
      name: r.name,
      status: selected.includes(r) ? 'NOT_RUN' : 'DISABLED',
      exitCode: null,
      runId: null,
      report: null,
      command: `perf ${runArgs(r, project).join(' ')}`,
    }));
  let worst = 0;
  for (const run of selected) {
    const outcome = outcomes.find((o) => o.name === run.name) as SuiteOutcome;
    const runId = freshRunId(ctx, run);
    console.log(`\n##### Suite ${suiteName}: ${run.name} (${runId})`);
    const code = await runChild(ctx, [...runArgs(run, project), '--run-id', runId]);
    const reportDir = path.join(loadReportsRoot(ctx.adapter), runId);
    Object.assign(outcome, {
      status: VERDICT_BY_EXIT[code] || 'ERROR',
      exitCode: code,
      runId,
      report: fs.existsSync(path.join(reportDir, 'report.html')) ? path.relative(ROOT, path.join(reportDir, 'report.html')) : null,
    });
    // Worst outcome wins: INVALID (3) > tooling error (2) > FAIL (1) > PASS (0).
    const rank = (c: number) => ({ 0: 0, 1: 1, 2: 2, 3: 3 })[c as 0 | 1 | 2 | 3] ?? 2;
    if (rank(code) > rank(worst)) worst = code;
    if (code !== 0 && resolved.stopOnFail) {
      console.log(`\nSuite stopped: "${run.name}" ended ${outcome.status} and stopOnFail is on.`);
      break;
    }
  }
  finishSuite(ctx, suiteName, startedAt, outcomes);
  return worst;
}
