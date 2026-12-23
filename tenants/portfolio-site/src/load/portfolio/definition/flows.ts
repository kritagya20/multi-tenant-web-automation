// The kinds of visit the load is made of, each with the steps it sends.

import type { FlowSpec } from '../../../../../../framework/framework-load/core/common/contracts/project-definition.ts';
import type { StepName } from './steps.ts';

export const FLOWS = {
  firstVisit: {
    description: 'A new visitor opens the page with an empty cache and downloads everything it needs',
    steps: ['open_home_page', 'load_page_assets', 'load_background_assets', 'get_visitor_stats', 'get_service_worker'],
  },
  returningVisit: {
    description: 'A visitor with a cached copy comes back; the service worker checks every file is still current',
    steps: ['revalidate_home_page', 'revalidate_assets', 'get_visitor_stats', 'revalidate_service_worker'],
  },
  resumeDownload: {
    description: 'A visitor on the page downloads the resume PDF',
    steps: ['download_resume'],
  },
} satisfies Record<string, FlowSpec & { steps: StepName[] }>;

export type FlowName = keyof typeof FLOWS;
export const FLOW_NAMES = Object.keys(FLOWS) as FlowName[];
