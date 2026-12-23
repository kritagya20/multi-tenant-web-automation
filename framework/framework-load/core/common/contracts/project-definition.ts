// Contract: what a project declares to the core (Java binding, step overlay, flows, abort metrics, paths). Shapes only.

import type { JavaExportsBinding } from '../bridge/java-export-file.ts';

// ---------------- project registry ----------------

export type HttpMethodName = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';

/**
 * One step of the project: which Java endpoint it sends, plus load-only facts. Method, path, success statuses and the
 * write flag are not declared here; they come from the Java endpoint enums (endpoints.json).
 */
export interface StepSpec {
  /** The Java endpoint, "<Enum>.<CONSTANT>" as in endpoints.json. */
  java: string;
  /** The method, when the Java endpoint allows more than one. */
  method?: HttpMethodName;
  /** Success statuses of this call when narrower than Java's (a subset), e.g. a first create 201 vs its replay 200. */
  expected?: number[];
  /** Fixed values for path parameters that are not per request, e.g. { appSlug: 'shop' }. */
  pathValues?: Record<string, string>;
  /** Send an Idempotency-Key header. Default: the Java write flag. */
  idempotencyKey?: boolean;
  /** true when every run sends it (setup/session steps): its threshold applies to every plan. */
  everyRun?: boolean;
}

/** A step resolved against the Java catalog: what the k6 HTTP client sends. */
export interface Endpoint {
  /** Project service (a key of ProjectDefinition.services). */
  service: string;
  method: HttpMethodName;
  /** Path template relative to the service base URL, e.g. "/resources/{id}". */
  path: string;
  expected: number[];
  /** The Java write flag (the call changes server data). */
  write: boolean;
  idempotencyKey: boolean;
}

export interface FlowSpec {
  /** Steps the flow sends (used for threshold scoping and S12). */
  steps: string[];
  description: string;
}

export interface AbortMetric {
  name: string;
  /** invalid = the test is broken (verdict INVALID); defect = the system is wrong (verdict FAIL). */
  meaning: 'invalid' | 'defect';
}

export interface ProjectDefinition {
  id: string;
  description: string;
  /** Environment fields holding the base URL of each service, e.g. { shop: "baseUrl" }. */
  services: Record<string, string>;
  /**
   * The app module of multi-tenant-web-automation this project loads: environments (hosts, allowed hosts, data source) come from its
   * Java config export, steps resolve against its endpoint enums and SQL files are read from its queries folder.
   * Request headers are the app's own (its k6 code). See core/common/bridge/.
   */
  javaExports: JavaExportsBinding;
  steps: Record<string, StepSpec>;
  flows: Record<string, FlowSpec>;
  abortMetrics: AbortMetric[];
  /** Counters printed in the summary and copied into run.json. */
  summaryCounters: string[];
  /** Additional project trend metrics copied into run.json. */
  summaryTrends?: string[];
  /** Paths relative to the app's load folder. SQL files live in the app module (src/test/resources/queries). */
  paths: {
    k6Entry: string;
    /** Folder of the load profiles, one JSON per use case (selected with --profile). */
    profiles: string;
    fixtures: string;
    pools: string;
    /** TestNG-style suite file: named runs, each with its profile, env and level. */
    suites: string;
  };
}
