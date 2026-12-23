// Target environment guard: every service URL must be https (or localhost) and on the environment's allow-list,
// and no host may contain a denied substring. PURE (S3). Throws with the exact fix.

export interface ResolvedEnvironment {
  name: string;
  urls: Record<string, string>;
  dataSource: 'db' | 'mock';
}

interface EnvironmentsFile {
  denySubstrings?: string[];
  environments?: Record<string, Record<string, unknown>>;
}

// Extracts the host name from an http(s) URL, or null.
function hostOf(url: unknown): string | null {
  const match = /^https?:\/\/([^/:?#]+)/i.exec(String(url || ''));
  return match && match[1] ? match[1].toLowerCase() : null;
}

const LOCAL = new Set(['localhost', '127.0.0.1']);

/** services: { serviceName: environmentField }, e.g. { shop: 'baseUrl', auth: 'authBaseUrl' }. */
export function resolveEnvironment(cfg: EnvironmentsFile, envName: string, services: Record<string, string>): ResolvedEnvironment {
  const envs = (cfg && cfg.environments) || {};
  const env = envs[envName];
  if (!env) throw new Error(`Unknown environment "${envName}". Known: ${Object.keys(envs).join(', ')}`);
  const deny = (cfg.denySubstrings || []).map((s) => String(s).toLowerCase());
  const allowed = ((env.allowedHosts as string[]) || []).map((h) => String(h).toLowerCase());
  const urls: Record<string, string> = {};
  for (const [service, field] of Object.entries(services)) {
    const url = env[field];
    const host = hostOf(url);
    if (!host) throw new Error(`environments.${envName}.${field} is empty or not an http(s) URL. ${String(env.source || '')}`.trim());
    if (!/^https:\/\//i.test(String(url)) && !LOCAL.has(host))
      throw new Error(`environments.${envName}.${field} must use https: ${String(url)}`);
    if (!allowed.includes(host))
      throw new Error(`Host "${host}" (${field}) is not in environments.${envName}.allowedHosts - refusing to send load.`);
    const hit = deny.find((d) => host.includes(d));
    if (hit) throw new Error(`Host "${host}" contains denied substring "${hit}" - refusing to send load.`);
    urls[service] = String(url).replace(/\/+$/, '');
  }
  const dataSource = env.dataSource === 'mock' ? 'mock' : 'db';
  if (dataSource === 'mock') {
    const notLocal = Object.values(urls)
      .map(hostOf)
      .filter((h) => !h || !LOCAL.has(h));
    if (notLocal.length) throw new Error(`environments.${envName}: dataSource "mock" is only allowed with localhost URLs`);
  }
  return { name: envName, urls, dataSource };
}
