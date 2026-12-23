// What every visit is given: the level of the run, the files of the build under test and the requests for them.

import type { FlowContext } from '../../../../../../../framework/framework-load/core/k6/flow/base-flow.ts';
import type { SiteFiles } from '../../definition/site-files.ts';
import type { SiteFileRequests } from '../../k6/requests/site-files.requests.ts';

export interface VisitContext extends FlowContext {
  files: SiteFiles;
  requests: SiteFileRequests;
}
