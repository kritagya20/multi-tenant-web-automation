// Reads queries.json (ContractExporter): the SQL files of the app module with the :name parameters the Java binder
// (NamedParameterSql) finds in each. The load framework reads the same files; comparing both parameter lists proves
// that Java and Node read every file the same way. PURE (S3).

import { parseExport } from './java-export-file.ts';

export interface QueryCatalogFile {
  schemaVersion: number;
  kind: 'query-catalog';
  generatedAt: string;
  /** Absolute folder the Java side scanned (forward slashes). */
  folder: string;
  queries: Record<string, { parameters: string[] }>;
}

// Parses queries.json.
export function parseQueryCatalog(text: string, origin: string): QueryCatalogFile {
  const doc = parseExport<QueryCatalogFile>(text, origin, 'query-catalog');
  if (!doc.queries) throw new Error(`${origin} has no "queries".`);
  return doc;
}

/**
 * Differences between the parameters Node finds (file -> names) and the ones Java found: a file only one side has, or
 * a file whose parameter sets differ. Order does not matter (both bind by name).
 */
export function compareQueryParameters(node: Record<string, string[]>, java: QueryCatalogFile): string[] {
  const problems: string[] = [];
  // Names as one comparable text: distinct and sorted
  const sorted = (names: string[]) => [...new Set(names)].sort().join(', ');
  for (const [file, names] of Object.entries(node)) {
    const entry = java.queries[file];
    if (!entry) problems.push(`${file}: not in queries.json (re-run the contract export)`);
    else if (sorted(names) !== sorted(entry.parameters))
      problems.push(`${file}: Node reads [${sorted(names)}], Java reads [${sorted(entry.parameters)}]`);
  }
  for (const file of Object.keys(java.queries))
    if (!node[file]) problems.push(`${file}: in queries.json but not on disk (re-run the contract export)`);
  return problems;
}
