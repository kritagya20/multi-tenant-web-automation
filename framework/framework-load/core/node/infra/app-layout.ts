// Where an app's Java module, load setup and SQL live in the repository. A tenant uses one of two layouts:
// - tenant module (tenants/<t>/pom.xml exists): tenants/<t> is the Maven module of every app of the tenant; the app's load
//   setup is tenants/<t>/src/load/<a> and its SQL is tenants/<t>/src/test/resources/queries/<a>.
// - one module per app: tenants/<t>/<t>-<a> is the app's module with src/load and src/test/resources/queries; the tenant's
//   shared code is the module tenants/<t>/tenant-<t>.

import fs from 'node:fs';
import path from 'node:path';
import { ROOT } from './repo-root.ts';

// Same rule as the Java side (Identifiers): a lower-case letter, then letters, digits or hyphens, at most 32
const NAME = /^[a-z][a-z0-9-]{0,31}$/;

/** Absolute tenants folder of the repository. */
export const TENANTS_DIR = path.resolve(ROOT, '..', '..', 'tenants');

// Throws unless tenant and app are plain names, so a value can never point outside tenants/
function checkNames(tenant: string, app: string): void {
  if (!NAME.test(tenant) || !NAME.test(app))
    throw new Error(`invalid tenant/app "${tenant}"/"${app}" (a lower-case letter, then lower-case letters, digits or hyphens)`);
}

/** True when the tenant is one Maven module for all its apps (tenants/<t>/pom.xml). */
export function isTenantModule(tenant: string): boolean {
  return fs.existsSync(path.join(TENANTS_DIR, tenant, 'pom.xml'));
}

/** Repo-relative Maven module of the app with forward slashes, for -pl: tenants/acme or tenants/<t>/<t>-<a>. */
export function moduleForMaven(tenant: string, app: string): string {
  checkNames(tenant, app);
  return isTenantModule(tenant) ? `tenants/${tenant}` : `tenants/${tenant}/${tenant}-${app}`;
}

/** Absolute folder of the app's Maven module. */
export function moduleDir(tenant: string, app: string): string {
  return path.resolve(ROOT, '..', '..', moduleForMaven(tenant, app));
}

/** Absolute load folder of the app (definition, profiles, suites, flows, adapter). */
export function loadDir(tenant: string, app: string): string {
  const module = moduleDir(tenant, app);
  return isTenantModule(tenant) ? path.join(module, 'src', 'load', app) : path.join(module, 'src', 'load');
}

/** Absolute folder of the app's SQL files (queries/<feature>/*.sql), shared with the Java tests. */
export function queriesDir(tenant: string, app: string): string {
  const queries = path.join(moduleDir(tenant, app), 'src', 'test', 'resources', 'queries');
  return isTenantModule(tenant) ? path.join(queries, app) : queries;
}

/** The src/main folders the app's Java exports are built from (the app module, plus tenant-<t> in the per-app layout). */
export function javaMainDirs(tenant: string, app: string): string[] {
  const dirs = [path.join(moduleDir(tenant, app), 'src', 'main')];
  if (!isTenantModule(tenant)) dirs.push(path.join(TENANTS_DIR, tenant, `tenant-${tenant}`, 'src', 'main'));
  return dirs;
}

/** Every app that has a load folder on disk, in either layout, sorted by tenant then app. */
export function appLoadDirs(): { tenant: string; app: string; dir: string }[] {
  if (!fs.existsSync(TENANTS_DIR)) return [];
  const out: { tenant: string; app: string; dir: string }[] = [];
  const subfolders = (dir: string) =>
    fs.existsSync(dir)
      ? fs
          .readdirSync(dir, { withFileTypes: true })
          .filter((e) => e.isDirectory())
          .map((e) => e.name)
          .sort()
      : [];
  for (const tenant of subfolders(TENANTS_DIR).filter((t) => NAME.test(t))) {
    const tenantModule = isTenantModule(tenant);
    const folders = tenantModule ? subfolders(path.join(TENANTS_DIR, tenant, 'src', 'load')) : subfolders(path.join(TENANTS_DIR, tenant));
    const prefix = tenantModule ? '' : `${tenant}-`;
    for (const folder of folders) {
      const app = folder.startsWith(prefix) ? folder.slice(prefix.length) : '';
      if (NAME.test(app) && fs.existsSync(loadDir(tenant, app))) out.push({ tenant, app, dir: loadDir(tenant, app) });
    }
  }
  return out;
}
