// Run metadata: ids, git, tool versions, config fingerprints and the host machine.

import os from 'node:os';
import path from 'node:path';
import type { Ctx } from '../project/adapter-contract.ts';
import { gitInfo } from '../infra/git-info.ts';
import { k6Version } from '../infra/k6-info.ts';
import { readJsonFile } from '../infra/json-files.ts';
import { ROOT } from '../infra/repo-root.ts';
import { sha256File } from '../infra/hashing.ts';
import { contractsDir } from '../infra/java-exports-files.ts';
import { profileFile, projectFile } from '../project/run-context.ts';

// Collects run metadata: ids, git, tool versions, config fingerprints and the host machine.
export function buildMeta(ctx: Ctx, runId: string, window: { start: string; end: string | null }): Record<string, unknown> {
  const pkg = readJsonFile(path.join(ROOT, 'package.json'));
  const p = ctx.adapter.definition.paths;
  // Fingerprint of one project config file for the current environment.
  const hash = (rel: string) => sha256File(projectFile(ctx.adapter, rel, ctx.envName));
  return {
    runId,
    project: ctx.adapter.definition.id,
    profile: ctx.profileName,
    env: ctx.envName,
    level: ctx.levelName,
    partitions: ctx.partitionIds,
    skipFlows: ctx.skipFlows,
    window,
    git: gitInfo(),
    versions: { core: pkg.version, k6: k6Version(), k6Pinned: pkg.perf.k6Version, node: process.version },
    configHashes: {
      profile: sha256File(profileFile(ctx.adapter, ctx.profileName)),
      // The Java contracts the run used (config.json holds secrets and is not fingerprinted)
      javaEndpoints: sha256File(path.join(contractsDir(ctx.adapter.definition.javaExports), 'endpoints.json')),
      javaQueries: sha256File(path.join(contractsDir(ctx.adapter.definition.javaExports), 'queries.json')),
      fixtures: hash(p.fixtures),
      poolMeta: hash(`${p.pools}/pool-meta.json`),
      seedApi: hash('config/seed-api.json'),
      dataPolicy: hash('config/data-policy.json'),
    },
    host: {
      hostname: os.hostname(),
      platform: `${os.platform()} ${os.release()}`,
      cpus: os.cpus().length,
      memGb: Math.round(os.totalmem() / 1e9),
    },
    createdAt: new Date().toISOString(),
  };
}
