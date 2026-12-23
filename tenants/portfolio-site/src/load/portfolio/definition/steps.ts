// Every request a visit sends. Method, path and statuses come from the Java enum SiteFileEndpoints; a step only says whether
// it is a fresh download (200) or a check that the visitor's cached copy is still current (304).

import type { StepSpec } from '../../../../../../framework/framework-load/core/common/contracts/project-definition.ts';

export const STEPS = {
  open_home_page: { java: 'SiteFileEndpoints.HOME_PAGE', expected: [200] },
  load_page_assets: { java: 'SiteFileEndpoints.ASSET', expected: [200] },
  load_background_assets: { java: 'SiteFileEndpoints.ASSET', expected: [200] },
  get_visitor_stats: { java: 'SiteFileEndpoints.VISITOR_STATS', expected: [200] },
  get_service_worker: { java: 'SiteFileEndpoints.SERVICE_WORKER', expected: [200] },
  revalidate_home_page: { java: 'SiteFileEndpoints.HOME_PAGE', expected: [304] },
  revalidate_assets: { java: 'SiteFileEndpoints.ASSET', expected: [304] },
  revalidate_service_worker: { java: 'SiteFileEndpoints.SERVICE_WORKER', expected: [304] },
  download_resume: { java: 'SiteFileEndpoints.RESUME', expected: [200] },
} satisfies Record<string, StepSpec>;

export type StepName = keyof typeof STEPS;
