// The standing data policy per environment: which partitions and items may be seeded, caps and refill factor.

import fs from 'node:fs';
import path from 'node:path';
import type { Ctx } from '../project/adapter-contract.ts';
import { readJsonFile } from '../infra/json-files.ts';

export interface Policy {
  enabled: boolean;
  autoRefillBeforeRun: boolean;
  /** refill target = units the level needs per partition x refillFactor */
  refillFactor: number;
  maxUnitsPerDay: number;
  /** partition ids the seeder may write to; empty = none */
  partitions: number[];
  /** item codes the seeder may create; seeded units are spread evenly across them */
  items: string[];
}

// Reads data-policy.json for the environment, or returns the reason seeding is not allowed.
export function loadPolicy(ctx: Ctx): { policy: Policy | null; problem: string | null } {
  const file = path.join(ctx.adapter.dir, 'config', 'data-policy.json');
  if (!fs.existsSync(file))
    return { policy: null, problem: `no ${path.relative(ctx.adapter.dir, file)}: seeding is disabled for every environment` };
  const all = readJsonFile(file);
  const p = (all.envs || {})[ctx.envName] as Policy | undefined;
  if (!p) return { policy: null, problem: `data-policy.json has no entry for env "${ctx.envName}": seeding is disabled there` };
  if (!p.enabled) return { policy: p, problem: `data-policy.json: seeding is disabled for env "${ctx.envName}" (enabled=false)` };
  if (!(p.refillFactor >= 1)) return { policy: p, problem: 'data-policy.json: refillFactor must be >= 1' };
  if (!Array.isArray(p.items) || !p.items.length)
    return { policy: p, problem: `data-policy.json: no items listed for env "${ctx.envName}"` };
  return { policy: p, problem: null };
}
