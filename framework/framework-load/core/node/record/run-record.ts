// The run record (run.json, schemaVersion 1): the single source every report is built from. Shapes only.

import type { Verdict } from '../../common/verdict/compute-verdict.ts';
import type { CheckResult } from '../project/adapter-contract.ts';
import type { ArtifactManifest, BusinessEvent, EndpointTelemetry, RequestTrace, TimelineBucket } from './telemetry-reader.ts';

export interface GateResult {
  id: string;
  level: 'PASS' | 'WARN' | 'FAIL';
  msg: string;
}

export interface StepStats {
  count: number;
  p50: number | null;
  p95: number | null;
  p99: number | null;
  max: number | null;
  thresholdOk: boolean | null;
}

export interface RunRecord {
  schemaVersion: 1 | 2;
  meta: Record<string, unknown>;
  plan: Record<string, unknown>;
  gates: GateResult[];
  preflight: { ok: boolean; summary: string[]; error?: string };
  data: { ok: boolean; skipped?: string; seededUnits: number; messages: string[] };
  /** Pre-run cleanup of leftovers (absent in records written before it existed). */
  cleanup?: { ok: boolean; skipped?: string; messages: string[]; counts: Record<string, number> };
  load: {
    ran: boolean;
    k6ExitCode: number | null;
    steps: Record<string, StepStats>;
    flows: Record<string, { successRate: number | null; failures: number | null }>;
    counters: Record<string, number>;
    rates: Record<string, number | null>;
    trends: Record<string, StepStats>;
    failedThresholds: string[];
    droppedIterations: number;
    httpRequests?: number;
  };
  generator: { samples: { t: string; cpu: number; memUsedPct: number }[]; cpuP90: number | null; cpuMax: number | null };
  correctness: { status: 'PASS' | 'FAIL' | 'SKIPPED' | 'ERROR' | 'NOT_RUN'; results: CheckResult[]; error?: string };
  failures: { flow: string; step: string; method: string; path: string; status: number; cid: string; rid: string; message: string }[];
  telemetry?: TelemetryRecord;
  reporting?: DetailedReportingRecord;
  verdict: { verdict: Verdict; reasons: string[]; exitCode: number };
}

export interface GenericReportTable {
  title: string;
  description?: string;
  columns: string[];
  rowCount: number;
  sampleRows: Record<string, unknown>[];
  sampleTruncated: boolean;
  artifact: ArtifactManifest;
}

export interface TelemetryRecord {
  status: 'NOT_RUN' | 'PASS' | 'INCOMPLETE' | 'ERROR';
  error?: string;
  expectedRequestCount: number;
  expectedBusinessEventCount: number;
  requestCount: number;
  businessEventCount: number;
  malformedLines: number;
  invalidRows: number;
  requestSamples: RequestTrace[];
  businessEventSamples: BusinessEvent[];
  requestSamplesTruncated: boolean;
  businessEventSamplesTruncated: boolean;
  endpoints: EndpointTelemetry[];
  timeline: TimelineBucket[];
  artifact?: ArtifactManifest;
  rawArtifact?: ArtifactManifest;
  exports?: Record<string, ArtifactManifest>;
}

export interface DetailedReportingRecord {
  status: 'NOT_RUN' | 'PASS' | 'INCOMPLETE' | 'ERROR';
  error?: string;
  artifact?: ArtifactManifest;
  tables: Record<string, GenericReportTable>;
}
