// Contract: the load profile (levels, stages, pass marks, safety limits) as read from load-profile.json. Shapes only.

// Core contracts shared by every layer: the project registry, the workload model and plan shapes.
// PURE: no k6/*, no node:* imports (gate S3). Project facts never live here, only their shapes (gate S16).

export type Mode = 'smoke' | 'load';

export interface Stage {
  duration: string;
  factor: number;
}

/** A level after defaults are merged in. Projects add their own fields (read through their WorkloadModel). */
export interface Level {
  name: string;
  description?: string;
  mode: Mode;
  smokeFlows?: string[];
  stages?: Stage[];
  requiresConfirm?: boolean;
  thinkTimeSeconds: { min: number; max: number };
  estimatedIterationSeconds?: Record<string, number>;
  [field: string]: unknown;
}

export interface ThresholdConfig {
  stepP95Ms: Record<string, number>;
  unexpectedResponseRateMax: number;
  flowSuccessRateMin: number;
  abortWhenUnexpectedRateAbove: number;
  abortDelay: string;
  /** Arrival-rate iterations k6 could not start. Over this the run is INVALID (offered load not delivered). */
  maxDroppedIterations?: number;
  /** Load-generator CPU p90 above this makes the run INVALID (latency inflated by the generator). */
  generatorCpuMaxPercent?: number;
  [field: string]: unknown;
}

export interface Profile {
  activeLevel: string;
  defaults?: Record<string, unknown>;
  levels: Record<string, Record<string, unknown>>;
  http?: HttpConfig;
  reporting?: ReportingConfig;
  thresholds: ThresholdConfig;
  safety: { maxVUs: number; maxPoolAgeMinutes: number; setupTimeout?: string; teardownTimeout?: string };
  [field: string]: unknown;
}

export interface HttpConfig {
  timeout?: string;
  sendIdempotencyKey?: boolean;
  sendTraceHeaders?: boolean;
  logUnexpectedPerVu?: number;
}

export interface ReportingConfig {
  requestTableMaxRows?: number;
  businessTableMaxRows?: number;
  largeTableMaxRows?: number;
  timelineMaxBuckets?: number;
  retainRawK6OutputOnSuccess?: boolean;
}
