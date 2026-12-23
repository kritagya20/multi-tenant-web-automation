// Node side of the Java bridge: finds and reads the files the Java exporters wrote (config.json per environment,
// endpoints.json, queries.json) and the app module's folders (src/load, queries), and hands the text to the
// pure readers in core/common/bridge/.

import fs from 'node:fs';
import path from 'node:path';
import type { JavaExportsBinding } from '../../common/bridge/java-export-file.ts';
import { type EndpointCatalogFile, parseEndpointCatalog } from '../../common/bridge/load-endpoint-catalog.ts';
import { parseQueryCatalog, type QueryCatalogFile } from '../../common/bridge/load-query-catalog.ts';
import { environmentsFile, type ExportedConfig, parseExportedConfig } from '../../common/bridge/load-resolved-config.ts';
import { javaMainDirs, moduleDir, moduleForMaven, queriesDir } from './app-layout.ts';
import { ROOT } from './repo-root.ts';

/** Folder of the Maven module the binding points to, relative to framework-load (e.g. ../../tenants/acme; see app-layout.ts). */
export function appModule(binding: JavaExportsBinding): string {
  return path.relative(ROOT, moduleDir(binding.tenant, binding.app));
}

/** Absolute folder of the app's SQL files (queries/<feature>/*.sql), shared with the Java tests. */
export function appQueriesDir(binding: JavaExportsBinding): string {
  return queriesDir(binding.tenant, binding.app);
}

/** Folder the exports are read from: EXPORTS_DIR when set (perf.ps1 sets it), else the app module's target/exports. */
export function exportsDir(binding: JavaExportsBinding): string {
  return process.env.EXPORTS_DIR ? path.resolve(process.env.EXPORTS_DIR) : path.resolve(ROOT, appModule(binding), 'target', 'exports');
}

/** Folder of endpoints.json and queries.json: contracts/<tenant>-<app>, so the apps of a tenant module do not overwrite each other. */
export function contractsDir(binding: JavaExportsBinding): string {
  return path.join(exportsDir(binding), 'contracts', `${binding.tenant}-${binding.app}`);
}

/** The Maven command that writes the exports, for error messages. */
export function exportCommand(binding: JavaExportsBinding, envName?: string): string {
  const module = moduleForMaven(binding.tenant, binding.app);
  const env = envName ? ` "-Dexport.env=${envName}" "-Dexport.mode=api"` : ' "-Dexport.env=<env>" "-Dexport.mode=api"';
  return `mvn -B -o -pl ${module} -am process-test-classes -P"export-config,export-contracts" "-Dframework.skipTests" "-Dexport.app=${binding.app}"${env} (from the repository root; on Windows perf.ps1 runs it for you)`;
}

/** config.json of one environment; throws with the export command when it is missing. */
export function readExportedConfig(binding: JavaExportsBinding, envName: string): ExportedConfig {
  const file = path.join(exportsDir(binding), `${binding.tenant}-${binding.app}-${envName}`, 'config.json');
  if (!fs.existsSync(file))
    throw new Error(
      `No Java config export for ${binding.tenant}/${binding.app}/${envName} at ${file}. Run: ${exportCommand(binding, envName)}`
    );
  return parseExportedConfig(fs.readFileSync(file, 'utf8'), file);
}

/** Every exported environment of the binding (one folder <tenant>-<app>-<env> each). */
export function readAllExportedConfigs(binding: JavaExportsBinding): ExportedConfig[] {
  const dir = exportsDir(binding);
  const prefix = `${binding.tenant}-${binding.app}-`;
  if (!fs.existsSync(dir)) return [];
  return fs
    .readdirSync(dir)
    .filter((name) => name.startsWith(prefix) && fs.existsSync(path.join(dir, name, 'config.json')))
    .sort()
    .map((name) => parseExportedConfig(fs.readFileSync(path.join(dir, name, 'config.json'), 'utf8'), path.join(dir, name, 'config.json')));
}

/** The contract files of the binding. */
export interface ContractFiles {
  endpoints: EndpointCatalogFile;
  queries: QueryCatalogFile;
  dir: string;
}

// endpoints.json and queries.json of the binding; throws with the export command when one is missing.
export function readContracts(binding: JavaExportsBinding): ContractFiles {
  const dir = contractsDir(binding);
  const files = {
    endpoints: path.join(dir, 'endpoints.json'),
    queries: path.join(dir, 'queries.json'),
  };
  for (const file of Object.values(files)) if (!fs.existsSync(file)) throw new Error(`Missing ${file}. Run: ${exportCommand(binding)}`);
  return {
    endpoints: parseEndpointCatalog(fs.readFileSync(files.endpoints, 'utf8'), files.endpoints),
    queries: parseQueryCatalog(fs.readFileSync(files.queries, 'utf8'), files.queries),
    dir,
  };
}

/** The environments object for the project: built from the Java export of envName (or of every exported env). */
export function environmentsFromJava(binding: JavaExportsBinding, fields: Record<string, string>, envName?: string) {
  const configs = envName ? [readExportedConfig(binding, envName)] : readAllExportedConfigs(binding);
  return environmentsFile(configs, binding, fields);
}

/** Newest modification time (ms) of the Java sources, config and SQL the exports come from, to tell whether they are stale. */
export function newestJavaSource(binding: JavaExportsBinding): number {
  let newest = 0;
  // Records the newest .java/.yml/.sql modification time under a folder.
  const walk = (dir: string) => {
    if (!fs.existsSync(dir)) return;
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) walk(full);
      else if (/\.(java|yml|sql)$/.test(entry.name)) newest = Math.max(newest, fs.statSync(full).mtimeMs);
    }
  };
  for (const dir of javaMainDirs(binding.tenant, binding.app)) walk(dir);
  walk(appQueriesDir(binding));
  return newest;
}
