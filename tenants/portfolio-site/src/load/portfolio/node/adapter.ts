// What the control plane needs from this app: the preflight that finds the files of the served build, and the check after the
// run that the site still serves the same ones.

import path from 'node:path';
import { requireResolvedSteps } from '../../../../../../framework/framework-load/core/common/bridge/load-endpoint-catalog.ts';
import type { Endpoint } from '../../../../../../framework/framework-load/core/common/contracts/project-definition.ts';
import { readContracts } from '../../../../../../framework/framework-load/core/node/infra/java-exports-files.ts';
import { readJsonFile, writeJsonFile } from '../../../../../../framework/framework-load/core/node/infra/json-files.ts';
import type { CheckResult, Ctx } from '../../../../../../framework/framework-load/core/node/project/adapter-contract.ts';
import { BaseLoadAdapter } from '../../../../../../framework/framework-load/core/node/project/base-load-adapter.ts';
import { PROJECT } from '../definition/project.ts';
import { type SiteFile, type SiteFiles, siteFilesPath } from '../definition/site-files.ts';
import type { StepName } from '../definition/steps.ts';
import { WORKLOAD } from '../definition/workload.ts';
import { listSiteFiles, SiteFileReader } from './site-file-reader.ts';

class PortfolioLoadAdapter extends BaseLoadAdapter {
  readonly definition = PROJECT;
  readonly workload = WORKLOAD;

  override async preflight(ctx: Ctx) {
    const files = await this.readServedBuild(ctx);
    writeJsonFile(this.poolFile(ctx), files);
    const all = listSiteFiles(files);
    const kilobytes = Math.round(all.reduce((sum, file) => sum + file.bytes, 0) / 1024);
    return { summary: [`  ${all.length} files, ${kilobytes} KB before compression, served at ${ctx.env.urls.site}`], pools: { files } };
  }

  async reconcile(ctx: Ctx): Promise<CheckResult[]> {
    const before = listSiteFiles(readJsonFile<SiteFiles>(this.poolFile(ctx)));
    const after = listSiteFiles(await this.readServedBuild(ctx));
    const describe = (files: SiteFile[]) => files.map((file) => `${file.name} ${file.etag}`);
    const known = new Set(describe(before));
    const changed = describe(after).filter((file) => !known.has(file));
    if (changed.length || after.length !== before.length)
      return [{ id: 'R1', status: 'FAIL', message: 'the site was rebuilt or changed during the run', sample: changed }];
    return [{ id: 'R1', status: 'PASS', message: `all ${after.length} files are served unchanged after the run` }];
  }

  // Reads the build the run's environment serves right now.
  private readServedBuild(ctx: Ctx): Promise<SiteFiles> {
    const binding = this.definition.javaExports;
    const endpoints = requireResolvedSteps(this.definition.steps, readContracts(binding).endpoints, binding);
    return new SiteFileReader(ctx.env.urls.site as string, endpoints as Record<StepName, Endpoint>).readAll();
  }

  // Where the preflight leaves the files it found for k6.
  private poolFile(ctx: Ctx): string {
    return path.join(this.dir, siteFilesPath(ctx.envName));
  }
}

export default new PortfolioLoadAdapter(path.resolve(import.meta.dirname, '..'));
