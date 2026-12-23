// Where the load setups of the apps live (see infra/app-layout.ts for both layouts) and the check that an app's adapter is bound
// to the tenant/app it was started for. The core never imports app code: each app starts the CLI with its own adapter (node/perf.ts).

import fs from 'node:fs';
import path from 'node:path';
import { appLoadDirs, loadDir } from '../infra/app-layout.ts';
import type { NodeAdapter } from './adapter-contract.ts';

/** Absolute load folder of an app (where its definition, profiles, suites, flows and adapter live). */
export function appLoadFolder(tenant: string, app: string): string {
  return loadDir(tenant, app);
}

/** Every app that has a load setup (a node/adapter.ts in its load folder), as { tenant, app }. */
export function appsWithLoad(): { tenant: string; app: string }[] {
  return appLoadDirs()
    .filter((a) => fs.existsSync(path.join(a.dir, 'node', 'adapter.ts')))
    .map(({ tenant, app }) => ({ tenant, app }));
}

/** Checks that the adapter an app started the CLI with is bound to the tenant/app named on the command line. */
export function checkAdapterBinding(adapter: NodeAdapter, tenant: string, app: string): NodeAdapter {
  const file = path.join(adapter.dir, 'node', 'adapter.ts');
  const binding = adapter.definition.javaExports;
  if (binding.tenant !== tenant || binding.app !== app)
    throw new Error(`${file}: definition is bound to ${binding.tenant}/${binding.app}, expected ${tenant}/${app}.`);
  if (adapter.definition.id !== `${tenant}-${app}`)
    throw new Error(`${file}: definition id must be "${tenant}-${app}" (it is "${adapter.definition.id}").`);
  return adapter;
}
