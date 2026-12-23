// Reads config.json, the resolved Java configuration of one run (ConfigExporter), and turns it into the environment
// entry the host guard and the CLI read. Replaces the project's own environments.json: hosts, allowed hosts, data
// source and offline defaults exist once, in the Java YAML layers. PURE (S3).

import { type JavaExportsBinding, parseExport } from './java-export-file.ts';

export interface ExportedConfig {
  schemaVersion: number;
  kind: 'resolved-config';
  generatedAt: string;
  run: { tenant: string; app: string; env: string; mode: string; key: string };
  services: Record<string, { baseUrl: string }>;
  allowedHosts: string[];
  sensitiveKeys: string[];
  values: Record<string, string>;
}

// Parses config.json and checks the sections the bridge reads.
export function parseExportedConfig(text: string, origin: string): ExportedConfig {
  const doc = parseExport<ExportedConfig>(text, origin, 'resolved-config');
  for (const field of ['run', 'services', 'allowedHosts', 'sensitiveKeys', 'values'] as const)
    if (doc[field] === undefined) throw new Error(`${origin} has no "${field}". Re-run the Java export.`);
  return doc;
}

/**
 * One environment entry: for every project service the field the project reads (project.services) set to Java base URL
 * + prefix, allowedHosts, dataSource, mockPort and defaults from load.*. The entry goes through the host guard
 * (resolveEnvironment) like every environment.
 */
export function environmentEntry(
  config: ExportedConfig,
  binding: JavaExportsBinding,
  fields: Record<string, string>
): Record<string, unknown> {
  const entry: Record<string, unknown> = {};
  for (const [projectService, field] of Object.entries(fields)) {
    const bound = binding.services[projectService];
    if (!bound) throw new Error(`javaExports.services has no binding for project service "${projectService}".`);
    const service = config.services[bound.service];
    if (!service)
      throw new Error(
        `${config.run.key}: Java config has no service "${bound.service}" (api.services.${bound.service}.baseUrl). Services: ${Object.keys(config.services).join(', ') || 'none'}.`
      );
    entry[field] = service.baseUrl.replace(/\/+$/, '') + bound.prefix;
  }
  const dataSource = config.values['load.dataSource'];
  if (dataSource !== 'db' && dataSource !== 'mock')
    throw new Error(`${config.run.key}: load.dataSource must be "db" or "mock" in the Java config (it is "${dataSource}").`);
  entry.allowedHosts = config.allowedHosts;
  entry.dataSource = dataSource;
  if (config.values['load.mockPort']) entry.mockPort = Number(config.values['load.mockPort']);
  const defaults: Record<string, string> = {};
  for (const [key, value] of Object.entries(config.values))
    if (key.startsWith('load.defaults.')) defaults[key.slice('load.defaults.'.length)] = value;
  if (Object.keys(defaults).length) entry.defaults = defaults;
  entry.source = `Java config ${config.run.key} exported ${config.generatedAt}`;
  return entry;
}

/** The environments object (denySubstrings + one entry per exported environment) that resolveEnvironment reads. */
export function environmentsFile(
  configs: ExportedConfig[],
  binding: JavaExportsBinding,
  fields: Record<string, string>
): { denySubstrings: string[]; environments: Record<string, Record<string, unknown>> } {
  const environments: Record<string, Record<string, unknown>> = {};
  for (const config of configs) {
    if (config.run.tenant !== binding.tenant || config.run.app !== binding.app)
      throw new Error(`Exported config is for ${config.run.key}, the project is bound to ${binding.tenant}/${binding.app}.`);
    environments[config.run.env] = environmentEntry(config, binding, fields);
  }
  return { denySubstrings: binding.denySubstrings, environments };
}
