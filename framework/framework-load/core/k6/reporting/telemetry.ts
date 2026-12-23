// Generic per-request and business-event telemetry for k6 outputs. It must not contain project vocabulary or secrets.

import exec from 'k6/execution';
import type { Metric } from 'k6/metrics';
import { CORE } from './core-metrics.ts';
import { assertTelemetryKey, redactTelemetryText } from '../../common/safety/telemetry-privacy.ts';
import { recordEvent } from '../logging/trail.ts';

export type TelemetryScalar = string | number | boolean | null | undefined;
export type TelemetryFields = Record<string, TelemetryScalar | TelemetryScalar[]>;

// Converts a telemetry value to the scalar representation supported by k6 metric metadata.
function encodeValue(key: string, value: TelemetryFields[string]): string | number | boolean | undefined {
  if (value === null || value === undefined) return undefined;
  assertTelemetryKey(key);
  const encoded = Array.isArray(value) ? JSON.stringify(value) : value;
  return typeof encoded === 'string' ? redactTelemetryText(key, encoded) : encoded;
}

// Reads VU/scenario dimensions when inside a VU; setup/teardown use stable sentinel values.
function executionDimensions(): { scenario: string; vu_id: number; iteration: number } {
  try {
    return { scenario: exec.scenario.name, vu_id: exec.vu.idInTest, iteration: exec.scenario.iterationInTest };
  } catch {
    return { scenario: 'setup', vu_id: 0, iteration: -1 };
  }
}

// Adds one metric point with temporary metadata, then restores the VU metadata exactly to prevent cross-event leakage.
function addWithMetadata(metric: Metric, value: number | boolean, fields: TelemetryFields): void {
  const metadata = exec.vu.metrics.metadata;
  const before = { ...metadata };
  for (const key of Object.keys(metadata)) delete metadata[key];
  try {
    for (const [key, raw] of Object.entries(fields)) {
      const encoded = encodeValue(key, raw);
      if (encoded !== undefined) metadata[key] = encoded;
    }
    const dimensions = executionDimensions();
    metadata.scenario = dimensions.scenario;
    metadata.vu_id = dimensions.vu_id;
    metadata.iteration = dimensions.iteration;
    metric.add(value);
  } finally {
    for (const key of Object.keys(metadata)) delete metadata[key];
    Object.assign(metadata, before);
  }
}

// Emits one generic request trace point; response_time_ms is the metric value and all context stays metadata, not tags.
export function emitRequestTrace(fields: TelemetryFields & { response_time_ms: number }): void {
  addWithMetadata(CORE.requestTrace, fields.response_time_ms, fields);
}

// Emits one generic project business event; projects own event_type and all business field names.
export function emitBusinessEvent(eventType: string, fields: TelemetryFields = {}): void {
  if (!eventType || !/^[a-z][a-z0-9_]{1,79}$/.test(eventType)) throw new Error(`invalid telemetry event_type "${eventType}"`);
  // The failure report is the trail's own output: it must not appear inside the trail it summarizes.
  if (eventType !== 'flow_failure_trail') recordEvent(eventType, fields);
  addWithMetadata(CORE.businessEvent, 1, { ...fields, event_type: eventType });
}
