// Reads endpoints.json (every Java EndpointContract enum of the app module, ContractExporter) and resolves the project's
// steps against it. Method, path, success statuses and the write flag come from Java only; the project's step overlay
// adds load-only facts (every-run, idempotency key, a narrower status for one call). PURE (S3).

import type { Endpoint, HttpMethodName, StepSpec } from '../contracts/project-definition.ts';
import { type JavaExportsBinding, parseExport } from './java-export-file.ts';

export interface ExportedOperation {
  method: HttpMethodName;
  write: boolean;
  expected: number[];
}

export interface ExportedEndpoint {
  service: string;
  path: string;
  pathParameters: string[];
  authenticationRequired: boolean;
  write: boolean;
  operations: ExportedOperation[];
  source: string;
}

export interface EndpointCatalogFile {
  schemaVersion: number;
  kind: 'endpoint-catalog';
  generatedAt: string;
  endpoints: Record<string, ExportedEndpoint>;
}

// Parses endpoints.json.
export function parseEndpointCatalog(text: string, origin: string): EndpointCatalogFile {
  const doc = parseExport<EndpointCatalogFile>(text, origin, 'endpoint-catalog');
  if (!doc.endpoints) throw new Error(`${origin} has no "endpoints".`);
  return doc;
}

// Resolves one step; returns the endpoint or the reason it cannot be resolved.
function resolveStep(step: string, spec: StepSpec, catalog: EndpointCatalogFile, binding: JavaExportsBinding): Endpoint | string {
  const java = catalog.endpoints[spec.java];
  if (!java) return `step "${step}": endpoints.json has no "${spec.java}" (add it to the app module's endpoint enums, then re-export)`;
  const services = Object.entries(binding.services).filter(([, bound]) => bound.service === java.service);
  if (services.length !== 1)
    return `step "${step}": ${spec.java} belongs to Java service "${java.service}", which ${services.length ? 'more than one' : 'no'} project service binds`;
  const [service, bound] = services[0]!;
  let operation: ExportedOperation | undefined;
  if (spec.method) operation = java.operations.find((op) => op.method === spec.method);
  else if (java.operations.length === 1) operation = java.operations[0];
  else return `step "${step}": ${spec.java} allows ${java.operations.map((op) => op.method).join(', ')}; name the method of this step`;
  if (!operation) return `step "${step}": ${spec.java} has no ${spec.method} operation`;
  if (!operation.expected.length)
    return `step "${step}": ${spec.java} declares no expected status for ${operation.method} (expectedStatuses in Java)`;
  if (spec.expected) {
    const outside = spec.expected.filter((code) => !operation.expected.includes(code));
    if (!spec.expected.length || outside.length)
      return `step "${step}": expected [${spec.expected.join(',')}] is not a narrowing of Java's [${operation.expected.join(',')}] for ${spec.java}`;
  }
  if (!java.path.startsWith(bound.prefix))
    return `step "${step}": ${spec.java} path ${java.path} does not start with the service prefix ${bound.prefix}`;
  let path = java.path.slice(bound.prefix.length);
  for (const [name, value] of Object.entries(spec.pathValues || {})) {
    if (!java.pathParameters.includes(name)) return `step "${step}": ${spec.java} has no path parameter {${name}}`;
    if (!value) return `step "${step}": path value for {${name}} is empty`;
    path = path.split(`{${name}}`).join(encodeURIComponent(value));
  }
  return {
    service,
    method: operation.method,
    path,
    expected: spec.expected || operation.expected,
    write: operation.write,
    idempotencyKey: spec.idempotencyKey ?? operation.write,
  };
}

/**
 * Every step of the project resolved against the Java catalog. problems lists each step that cannot be resolved (the
 * gate prints them; k6 init refuses to start with any).
 */
export function resolveSteps(
  steps: Record<string, StepSpec>,
  catalog: EndpointCatalogFile,
  binding: JavaExportsBinding
): { endpoints: Record<string, Endpoint>; problems: string[] } {
  const endpoints: Record<string, Endpoint> = {};
  const problems: string[] = [];
  for (const [step, spec] of Object.entries(steps)) {
    const resolved = resolveStep(step, spec, catalog, binding);
    if (typeof resolved === 'string') problems.push(resolved);
    else endpoints[step] = resolved;
  }
  return { endpoints, problems };
}

/** resolveSteps that throws with every problem; for k6 init, where a half-resolved catalog must never send. */
export function requireResolvedSteps(
  steps: Record<string, StepSpec>,
  catalog: EndpointCatalogFile,
  binding: JavaExportsBinding
): Record<string, Endpoint> {
  const { endpoints, problems } = resolveSteps(steps, catalog, binding);
  if (problems.length) throw new Error(`The steps do not match the Java endpoint catalog:\n - ${problems.join('\n - ')}`);
  return endpoints;
}
