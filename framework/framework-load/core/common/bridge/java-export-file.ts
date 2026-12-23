// What every Java export file has in common (kind + schema version), and how a project binds to the exports of one
// tenant/app of multi-tenant-web-automation. PURE (S3): parses text that the caller read (k6 open() or node fs).

/** Schema version of the export files this framework reads (ContractExporter / ConfigExporter SCHEMA_VERSION). */
export const EXPORT_SCHEMA_VERSION = 1;

/**
 * How a project maps onto the Java exports of one app (its Maven module: tenants/<tenant>, or tenants/<tenant>/<tenant>-<app>; see core/node/infra/app-layout.ts).
 * services: project service -> Java service and the path prefix the project's base URLs carry (the Java base URL has
 * none; the catalog paths of a step start after it).
 */
export interface JavaExportsBinding {
  tenant: string;
  app: string;
  services: Record<string, { service: string; prefix: string }>;
  /** Host substrings that must never receive load (the load framework's own guard, independent of Java). */
  denySubstrings: string[];
}

// Parses one exported file and checks its kind and schema version; throws naming the file and the fix.
export function parseExport<T extends { schemaVersion: number; kind: string }>(text: string, origin: string, kind: T['kind']): T {
  let doc: T;
  try {
    doc = JSON.parse(text.replace(/^\uFEFF/, '')) as T;
  } catch (e) {
    throw new Error(`${origin} is not valid JSON: ${(e as Error).message}`);
  }
  if (!doc || doc.kind !== kind) throw new Error(`${origin} is not a ${kind} export (kind "${doc && doc.kind}").`);
  if (doc.schemaVersion !== EXPORT_SCHEMA_VERSION)
    throw new Error(
      `${origin} has schema version ${doc.schemaVersion}; this framework reads ${EXPORT_SCHEMA_VERSION}. Re-run the Java export.`
    );
  return doc;
}
