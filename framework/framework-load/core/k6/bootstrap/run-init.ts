// What every k6 entry script reads in init: the run's required environment variables, its load profile, the Java exports
// (config.json of the environment, endpoints.json) and the resolved target environment. An app adds only its own fixtures and headers.

import { parseEndpointCatalog, requireResolvedSteps } from '../../common/bridge/load-endpoint-catalog.ts';
import { environmentsFile, parseExportedConfig } from '../../common/bridge/load-resolved-config.ts';
import type { Profile } from '../../common/contracts/profile.ts';
import type { ProjectDefinition } from '../../common/contracts/project-definition.ts';
import { resolveEnvironment } from '../../common/safety/environment-guard.ts';
import { setFailureDetailLimit } from '../logging/failure-report.ts';
import { DEFAULT_DETAIL_LIMIT } from '../logging/log.ts';

/** Reads a required k6 environment variable that the perf CLI sets; there are no defaults. */
export function requiredEnv(name: string): string {
  const value = __ENV[name];
  if (!value) throw new Error(`${name} is not set. Start k6 through the perf CLI (perf.ps1), which sets it.`);
  return value;
}

/** Reads a text file in k6 init, naming what to do when it is missing. */
export function loadTextFile(path: string, hint: string): string {
  try {
    return open(path);
  } catch {
    throw new Error(`Cannot read ${path}. ${hint}`);
  }
}

/** Reads and parses a JSON file in k6 init, with a helpful error. */
export function loadJsonFile<T>(path: string, hint: string): T {
  const text = loadTextFile(path, hint);
  try {
    return JSON.parse(text) as T;
  } catch (error) {
    throw new Error(`${path} is not valid JSON: ${(error as Error).message}`);
  }
}

/** The Java exports of the project's tenant and app for one environment, read from EXPORTS_DIR (the perf CLI sets it). */
export function loadJavaExports(project: ProjectDefinition, envName: string) {
  const binding = project.javaExports;
  const dir = __ENV.EXPORTS_DIR;
  if (!dir) throw new Error('EXPORTS_DIR is not set. Start k6 through the perf CLI (perf.ps1 run ...), which runs the Java exports first.');
  const base = dir.replace(/\\/g, '/');
  const hint = `Run the Java exports for ${binding.tenant}/${binding.app}/${envName} (perf.ps1 does this).`;
  const configFile = `${base}/${binding.tenant}-${binding.app}-${envName}/config.json`;
  const config = parseExportedConfig(loadTextFile(configFile, hint), configFile);
  const catalogFile = `${base}/contracts/${binding.tenant}-${binding.app}/endpoints.json`;
  const catalog = parseEndpointCatalog(loadTextFile(catalogFile, hint), catalogFile);
  return {
    config,
    environments: environmentsFile([config], binding, project.services),
    endpoints: requireResolvedSteps(project.steps, catalog, binding),
  };
}

/**
 * Reads the run's profile and environment and the Java exports. `profilePath` turns a profile name into a path that
 * open() can read; the app builds it with import.meta.resolve so every entry script reads the same files.
 */
export function initRun(project: ProjectDefinition, profilePath: (name: string) => string) {
  const profileName = requiredEnv('PROFILE');
  const profile = loadJsonFile<Profile>(
    profilePath(profileName),
    `No load profile "${profileName}" in profiles/ (perf.ps1 -Profile <name>).`
  );
  setFailureDetailLimit(profile.http?.logUnexpectedPerVu ?? DEFAULT_DETAIL_LIMIT);
  const envName = requiredEnv('TARGET_ENV');
  const java = loadJavaExports(project, envName);
  const runId = requiredEnv('RUN_ID');
  const target = resolveEnvironment(java.environments as never, envName, project.services);
  return { profileName, profile, envName, runId, java, target };
}
