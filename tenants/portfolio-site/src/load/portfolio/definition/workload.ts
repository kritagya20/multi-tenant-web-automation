// How a level turns into load: visits per hour of each flow. Visits consume no data and share one site, so there is one partition.

import type { Level } from '../../../../../../framework/framework-load/core/common/contracts/profile.ts';
import type { WorkloadModel } from '../../../../../../framework/framework-load/core/common/contracts/workload-model.ts';
import { FLOW_NAMES } from './flows.ts';

// The visitsPerHour section of a level (empty when the level has none).
function visitsPerHour(level: Level): Record<string, unknown> {
  return (level.visitsPerHour as Record<string, unknown> | undefined) || {};
}

export const WORKLOAD: WorkloadModel = {
  allFlows: FLOW_NAMES,
  validateLevel(level, where) {
    if (level.mode !== 'load') return [];
    const rates = visitsPerHour(level);
    const errors = Object.keys(rates)
      .filter((flow) => !(FLOW_NAMES as string[]).includes(flow))
      .map((flow) => `${where}.visitsPerHour has unknown flow "${flow}"`);
    for (const flow of FLOW_NAMES) {
      const rate = rates[flow];
      if (!(typeof rate === 'number' && rate >= 0)) errors.push(`${where}.visitsPerHour.${flow} must be a number >= 0`);
    }
    return errors;
  },
  partitions: () => 1,
  rates: (level) => FLOW_NAMES.map((flow) => ({ flow, perHour: Number(visitsPerHour(level)[flow]) })),
  fixed: () => [],
  consumers: () => [],
};
