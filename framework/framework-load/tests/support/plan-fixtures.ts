// A small profile and workload shared by the planning tests: one flow that consumes units and one that does not.

import type { Profile } from '../../core/common/contracts/profile.ts';
import type { ProjectDefinition } from '../../core/common/contracts/project-definition.ts';
import type { WorkloadModel } from '../../core/common/contracts/workload-model.ts';

/** A valid profile; each test changes its own copy. */
export function sampleProfile(): Profile {
  return {
    activeLevel: 'L0',
    defaults: { thinkTimeSeconds: { min: 1, max: 2 }, estimatedIterationSeconds: { browse: 2, order: 4 } },
    levels: {
      L0: { mode: 'smoke', smokeFlows: ['browse', 'order'], thinkTimeSeconds: { max: 1 } },
      L1: {
        mode: 'load',
        stages: [
          { duration: '1m', factor: 1 },
          { duration: '1m', factor: 0 },
        ],
      },
    },
    thresholds: {
      stepP95Ms: { open_list: 100, create_order: 300 },
      unexpectedResponseRateMax: 0.01,
      flowSuccessRateMin: 0.99,
      abortWhenUnexpectedRateAbove: 0.5,
      abortDelay: '10s',
    },
    safety: { maxVUs: 50, maxPoolAgeMinutes: 10 },
  };
}

export const SAMPLE_WORKLOAD: WorkloadModel = {
  allFlows: ['browse', 'order'],
  validateLevel: () => [],
  partitions: () => 2,
  rates: () => [
    { flow: 'browse', perHour: 3600 },
    { flow: 'order', perHour: 360 },
  ],
  fixed: () => [],
  consumers: () => [{ kind: 'item', flow: 'order', unitsPerIteration: 3 }],
};

export const SAMPLE_PROJECT: ProjectDefinition = {
  id: 'acme-shop',
  description: 'sample',
  services: { shop: 'baseUrl' },
  javaExports: { tenant: 'acme', app: 'shop', services: { shop: { service: 'shop', prefix: '/api' } }, denySubstrings: ['prod'] },
  steps: { open_list: { java: 'ShopEndpoints.LIST' }, create_order: { java: 'ShopEndpoints.ORDER' } },
  flows: {
    browse: { description: 'reads the list', steps: ['open_list'] },
    order: { description: 'creates an order', steps: ['create_order'] },
  },
  abortMetrics: [{ name: 'wrong_total', meaning: 'defect' }],
  summaryCounters: [],
  paths: { k6Entry: 'k6/main.ts', profiles: 'profiles', fixtures: 'config/f.{env}.json', pools: 'data/pools', suites: 'suites.json' },
};
