// Context building shared by every CLI command: the app's load adapter + environment + profile + plan.
import fs from 'node:fs';
import path from 'node:path';
import { resolveEnvironment } from '../../common/safety/environment-guard.ts';
import { buildPlan } from '../../common/planning/build-plan.ts';
import { validateProfile } from '../../common/planning/validate-profile.ts';
import { parseNameList } from '../../common/units/lists.ts';
import type { Profile } from '../../common/contracts/profile.ts';
import { checkAdapterBinding } from './adapter-loader.ts';
import type { Ctx, EnvConfig, NodeAdapter } from './adapter-contract.ts';
import { loadDotEnv } from '../infra/env-file.ts';
import { readJsonFile } from '../infra/json-files.ts';
import { environmentsFromJava } from '../infra/java-exports-files.ts';
import { str } from '../infra/command-line-args.ts';
import type { Args } from '../infra/command-line-args.ts';

// Resolves a path inside a project folder, filling the {env} placeholder.
export function projectFile(adapter: NodeAdapter, relPath: string, envName?: string): string {
  return path.join(adapter.dir, envName ? relPath.replace('{env}', envName) : relPath);
}

/** Loads the project's .env, then the environment's `defaults` (only where the variable is unset). Hosts come from the Java config export. */
export function loadEnvironment(adapter: NodeAdapter, envName: string): EnvConfig {
  loadDotEnv(path.join(adapter.dir, 'config', '.env'));
  const file = environmentsFromJava(adapter.definition.javaExports, adapter.definition.services, envName);
  const resolved = resolveEnvironment(file, envName, adapter.definition.services);
  const raw = (file.environments || {})[envName] || {};
  for (const [k, v] of Object.entries((raw.defaults || {}) as Record<string, string>))
    if (process.env[k] === undefined) process.env[k] = String(v);
  return { ...resolved, raw };
}

/** Names of the app's load profiles (one JSON per use case under paths.profiles). */
export function listProfiles(adapter: NodeAdapter): string[] {
  const dir = projectFile(adapter, adapter.definition.paths.profiles);
  if (!fs.existsSync(dir)) return [];
  return fs
    .readdirSync(dir)
    .filter((f) => f.endsWith('.json'))
    .map((f) => f.slice(0, -'.json'.length))
    .sort();
}

/** File of one load profile. */
export function profileFile(adapter: NodeAdapter, name: string): string {
  if (!/^[a-z0-9][a-z0-9-]*$/.test(name)) throw new Error(`invalid profile name "${name}" (lower-case letters, digits and -)`);
  return projectFile(adapter, `${adapter.definition.paths.profiles}/${name}.json`);
}

// Reads and validates one load profile of the app; throws with the full list of errors.
export function loadProfile(adapter: NodeAdapter, name: string): Profile {
  const file = profileFile(adapter, name);
  if (!fs.existsSync(file))
    throw new Error(`no load profile "${name}" in ${path.dirname(file)} (profiles: ${listProfiles(adapter).join(', ') || 'none'})`);
  const profile = readJsonFile<Profile>(file);
  const errors = validateProfile(profile, adapter.workload);
  if (errors.length) throw new Error(`load profile "${name}" is invalid:\n - ${errors.join('\n - ')}`);
  return profile;
}

// Reads a required option; there are no defaults (perf.ps1 passes -Tenant, -App, -Env, -Profile).
function required(args: Args, name: string, envVar?: string): string {
  const value = str(args[name]) || (envVar ? process.env[envVar] : undefined);
  if (!value)
    throw new Error(`Name the ${name}: --${name} <value> (perf.ps1 -${name[0]!.toUpperCase()}${name.slice(1)}). There is no default.`);
  return value;
}

// Builds what every command needs: adapter, environment, profile, plan and partition ids.
export async function buildCtx(appAdapter: NodeAdapter, args: Args, opts: { needPlan?: boolean } = {}): Promise<Ctx> {
  const adapter = checkAdapterBinding(appAdapter, required(args, 'tenant'), required(args, 'app'));
  const envName = required(args, 'env', 'TARGET_ENV');
  const profileName = required(args, 'profile', 'PROFILE');
  const env = loadEnvironment(adapter, envName);
  const profile = loadProfile(adapter, profileName);
  const levelName = str(args.level) || process.env.LEVEL || profile.activeLevel;
  const skipFlows = parseNameList(str(args['skip-flows']) || process.env.SKIP_FLOWS);
  const fixturesExist = fs.existsSync(projectFile(adapter, adapter.definition.paths.fixtures, envName));
  const available = fixturesExist ? adapter.availablePartitions(envName, args) : undefined;
  const plan = buildPlan(profile, levelName, adapter.workload, {
    availablePartitions: opts.needPlan === false ? undefined : available,
    skipFlows,
  });
  const partitionIds = fixturesExist ? adapter.partitionIds(envName, args, plan.budget.partitions) : [];
  return { adapter, envName, env, profileName, levelName, profile, plan, partitionIds, skipFlows, args };
}
