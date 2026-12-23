// k6 entry of the portfolio load tests, started by the perf CLI (node/perf.ts): plan, options and one exported function per flow.

import { initRun, loadJsonFile } from '../../../../../../framework/framework-load/core/k6/bootstrap/run-init.ts';
import {
  assertRunAllowed,
  buildRunOptions,
  makeSummaryHandler,
  planRun,
} from '../../../../../../framework/framework-load/core/k6/entry/run-plan.ts';
import { HttpClient } from '../../../../../../framework/framework-load/core/k6/http/http-client.ts';
import { PROJECT } from '../definition/project.ts';
import { type SiteFiles, siteFilesPath } from '../definition/site-files.ts';
import type { StepName } from '../definition/steps.ts';
import { WORKLOAD } from '../definition/workload.ts';
import { FirstVisitFlow } from '../flows/visits/first-visit.flow.ts';
import { ResumeDownloadFlow } from '../flows/visits/resume-download.flow.ts';
import { ReturningVisitFlow } from '../flows/visits/returning-visit.flow.ts';
import type { VisitContext } from '../flows/shared/visit-context.ts';
import { SiteFileRequests } from './requests/site-files.requests.ts';

const { profile, envName, runId, java, target } = initRun(PROJECT, (name) => import.meta.resolve(`../profiles/${name}.json`));
const { levelName, plan } = planRun({ profile, workload: WORKLOAD, availablePartitions: 1 });
assertRunAllowed(plan, levelName);

const files = loadJsonFile<SiteFiles>(import.meta.resolve(`../${siteFilesPath(envName)}`), 'The perf CLI writes it in the preflight step.');

const client = new HttpClient<StepName>({
  endpoints: java.endpoints,
  baseUrls: target.urls,
  runId,
  config: profile.http || {},
  headers: () => ({}),
});

export const options = {
  ...buildRunOptions({
    profile,
    plan,
    project: PROJECT,
    extraThresholds: {},
    userAgent: 'portfolio-load-test',
    runId,
    envName,
    levelName,
  }),
  // Every iteration is another visitor, who opens connections of their own
  noVUConnectionReuse: true,
};

const context: VisitContext = { level: plan.level, files, requests: new SiteFileRequests(client) };

export const firstVisit = new FirstVisitFlow(context).toScenario();
export const returningVisit = new ReturningVisitFlow(context).toScenario();
export const resumeDownload = new ResumeDownloadFlow(context).toScenario();

export const handleSummary = makeSummaryHandler({ title: 'Portfolio site visits', runId, envName, levelName, plan, project: PROJECT });
