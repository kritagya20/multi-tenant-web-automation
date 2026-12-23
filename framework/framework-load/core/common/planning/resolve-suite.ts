// Suite files (TestNG-style): an ordered list of runs, each selecting a level, partitions, flows and options.
// PURE (S3): no k6/*, no node:*. A suite only SELECTS; load numbers stay in the load profile (CONTRIBUTING.md section 11, rule 3).

/** Options a suite may set once (suite defaults) and a run may override. */
export interface SuiteRunOptions {
  env?: string;
  partitions?: number[];
  items?: string;
  minUnits?: number;
  confirm?: boolean;
  /** flow name -> true (run) / false (skip). Unlisted flows keep the level's default. */
  flows?: Record<string, boolean>;
}

export interface SuiteRunSpec extends SuiteRunOptions {
  name: string;
  enabled?: boolean;
  level: string;
}

export interface SuiteSpec extends SuiteRunOptions {
  /** The load profile (use case) every run of the suite uses; its levels are the only valid ones. Required. */
  profile: string;
  description?: string;
  stopOnFail?: boolean;
  runs: SuiteRunSpec[];
}

export interface SuiteFile {
  suites: Record<string, SuiteSpec>;
}

/** A run after suite defaults and run overrides are merged; ready to become one `perf run`. */
export interface ResolvedSuiteRun {
  name: string;
  profile: string;
  enabled: boolean;
  env: string;
  level: string;
  partitions: number[];
  items?: string;
  minUnits?: number;
  confirm: boolean;
  skipFlows: string[];
}

export interface SuiteVocabulary {
  levels: Record<string, { requiresConfirm?: unknown }>;
  flows: string[];
}

const KNOWN_SUITE_KEYS = new Set([
  'profile',
  'description',
  'stopOnFail',
  'runs',
  'env',
  'partitions',
  'items',
  'minUnits',
  'confirm',
  'flows',
]);
const KNOWN_RUN_KEYS = new Set(['name', 'enabled', 'level', 'env', 'partitions', 'items', 'minUnits', 'confirm', 'flows']);

// Returns the keys of an object that are not in the allowed set (typos must fail, not be ignored).
function unknownKeys(value: object, allowed: Set<string>): string[] {
  return Object.keys(value).filter((key) => !key.startsWith('_') && !allowed.has(key));
}

// Checks the option fields shared by suites and runs; returns problems prefixed with where they are.
function checkOptions(at: string, o: SuiteRunOptions, flows: string[], errors: string[]): void {
  if (o.env !== undefined && (typeof o.env !== 'string' || !o.env)) errors.push(`${at}.env must be a non-empty string`);
  if (o.partitions !== undefined && (!Array.isArray(o.partitions) || o.partitions.some((s) => !Number.isInteger(s) || s <= 0)))
    errors.push(`${at}.partitions must be a list of positive partition ids`);
  if (o.items !== undefined && (typeof o.items !== 'string' || !o.items)) errors.push(`${at}.items must be text (codes or "auto")`);
  if (o.minUnits !== undefined && (!Number.isInteger(o.minUnits) || o.minUnits < 1))
    errors.push(`${at}.minUnits must be a whole number >= 1`);
  if (o.confirm !== undefined && typeof o.confirm !== 'boolean') errors.push(`${at}.confirm must be true or false`);
  if (o.flows !== undefined) {
    if (!o.flows || typeof o.flows !== 'object' || Array.isArray(o.flows)) errors.push(`${at}.flows must be { "flowName": true|false }`);
    else
      for (const [flow, on] of Object.entries(o.flows)) {
        if (!flows.includes(flow)) errors.push(`${at}.flows.${flow} is not a flow of this project (known: ${flows.join(', ')})`);
        if (typeof on !== 'boolean') errors.push(`${at}.flows.${flow} must be true or false`);
      }
  }
}

/** Validates one suite and merges defaults into its runs. Returns every problem found, never just the first. */
export function resolveSuite(
  file: SuiteFile,
  suiteName: string,
  vocab: SuiteVocabulary,
  defaultEnv: string
): { runs: ResolvedSuiteRun[]; stopOnFail: boolean; errors: string[] } {
  const errors: string[] = [];
  const suites = file && typeof file === 'object' && file.suites && typeof file.suites === 'object' ? file.suites : null;
  if (!suites) return { runs: [], stopOnFail: true, errors: ['suite file must contain { "suites": { ... } }'] };
  const suite = suites[suiteName];
  if (!suite)
    return { runs: [], stopOnFail: true, errors: [`unknown suite "${suiteName}" (known: ${Object.keys(suites).join(', ') || 'none'})`] };
  const at = `suites.${suiteName}`;
  for (const key of unknownKeys(suite, KNOWN_SUITE_KEYS)) errors.push(`${at}.${key} is not a suite option`);
  if (suite.stopOnFail !== undefined && typeof suite.stopOnFail !== 'boolean') errors.push(`${at}.stopOnFail must be true or false`);
  if (typeof suite.profile !== 'string' || !suite.profile) errors.push(`${at}.profile is required (the load profile its runs use)`);
  checkOptions(at, suite, vocab.flows, errors);
  if (!Array.isArray(suite.runs) || !suite.runs.length) errors.push(`${at}.runs must list at least one run`);
  const runs: ResolvedSuiteRun[] = [];
  const names = new Set<string>();
  (Array.isArray(suite.runs) ? suite.runs : []).forEach((run, i) => {
    const rat = `${at}.runs[${i}]`;
    if (!run || typeof run !== 'object') {
      errors.push(`${rat} must be an object`);
      return;
    }
    for (const key of unknownKeys(run, KNOWN_RUN_KEYS)) errors.push(`${rat}.${key} is not a run option`);
    if (typeof run.name !== 'string' || !run.name.trim()) errors.push(`${rat}.name is required`);
    else if (names.has(run.name)) errors.push(`${rat}.name "${run.name}" is used twice in the suite`);
    else names.add(run.name);
    if (run.enabled !== undefined && typeof run.enabled !== 'boolean') errors.push(`${rat}.enabled must be true or false`);
    const level = vocab.levels[run.level];
    if (!level) errors.push(`${rat}.level "${run.level}" is not a level of profile "${suite.profile}"`);
    checkOptions(rat, run, vocab.flows, errors);
    const flows = { ...(suite.flows || {}), ...(run.flows || {}) };
    const confirm = run.confirm ?? suite.confirm ?? false;
    const enabled = run.enabled !== false;
    if (level && level.requiresConfirm && !confirm && enabled)
      errors.push(`${rat}: level ${run.level} requires confirmation - set "confirm": true on the run or the suite`);
    runs.push({
      name: String(run.name || `run ${i + 1}`),
      profile: String(suite.profile || ''),
      enabled,
      env: run.env || suite.env || defaultEnv,
      level: run.level,
      partitions: run.partitions || suite.partitions || [],
      items: run.items ?? suite.items,
      minUnits: run.minUnits ?? suite.minUnits,
      confirm,
      skipFlows: Object.entries(flows)
        .filter(([, on]) => on === false)
        .map(([flow]) => flow),
    });
  });
  return { runs, stopOnFail: suite.stopOnFail !== false, errors };
}

/** The `perf run` command-line words for one resolved run of the given app. */
export function runArgs(run: ResolvedSuiteRun, app: { tenant: string; app: string }): string[] {
  const out = ['run', '--tenant', app.tenant, '--app', app.app, '--profile', run.profile, '--env', run.env, '--level', run.level];
  if (run.partitions.length) out.push('--partitions', run.partitions.join(','));
  if (run.skipFlows.length) out.push('--skip-flows', run.skipFlows.join(','));
  if (run.items) out.push('--items', run.items);
  if (run.minUnits !== undefined) out.push('--min-units', String(run.minUnits));
  if (run.confirm) out.push('--confirm');
  return out;
}
