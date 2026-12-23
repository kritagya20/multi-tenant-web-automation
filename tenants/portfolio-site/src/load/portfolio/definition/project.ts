// What this app declares to the load engine: its Java binding, steps, flows and folders.

import type { ProjectDefinition } from '../../../../../../framework/framework-load/core/common/contracts/project-definition.ts';
import { FLOWS } from './flows.ts';
import { STEPS } from './steps.ts';

export const PROJECT: ProjectDefinition = {
  id: 'portfolio-site-portfolio',
  description: 'Portfolio site: visits to a locally served production build',
  services: { site: 'siteBaseUrl' },
  javaExports: {
    tenant: 'portfolio-site',
    app: 'portfolio',
    services: { site: { service: 'site', prefix: '' } },
    // GitHub Pages serves the live site and is not ours to load, whatever the configuration says
    denySubstrings: ['github'],
  },
  steps: STEPS,
  flows: FLOWS,
  abortMetrics: [],
  summaryCounters: [],
  paths: {
    k6Entry: 'k6/main.ts',
    profiles: 'profiles',
    fixtures: 'config/fixtures.{env}.json',
    pools: 'data/pools',
    suites: 'suites/suites.json',
  },
};
