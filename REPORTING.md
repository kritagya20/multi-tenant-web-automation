# Reporting

Our reporting layer is **custom**: the dashboard, the run model and the API/step correlation are all built in
`framework-core`, not taken from a library. This page explains what each run produces, how it is built, how to read it,
and how to recover it if a run is killed. It is the reference for the reporting code; the per-area READMEs link here.

> Tracked on purpose (the `docs/` folder is git-ignored). Keep this file in step with the reporting code when it changes.

---

## 1. What a run produces

One run writes one folder per app:

```
tenants/<tenant>/ExtentReports/<tenant>-<app>/<yyyy-MM-dd__HH-mm-ss>/
 ├─ insights.html        PRIMARY. Single-pane dashboard: verdict, KPIs, failure root cause, full
 │                       per-scenario drilldown (steps as log lines + stack traces + nested API calls),
 │                       analytics charts, and a filterable API Health view.
 ├─ runJson/<run>.json   The run model everything else is built from (the source of truth).
 ├─ TestSummary.xlsx     Executive summary (one row per test) + a step/API execution trace.
 ├─ Screenshots/         UI failure screenshots (captured on failure only).
 ├─ ApiTrace.xlsx        Every REST call (framework-api), redacted, with a curl for failed tests.
 └─ AutomationReport.html  Extent report — OPT-IN (off by default; it duplicates insights.html).
```

- **`insights.html` is the report you open.** It is self-contained (one HTML file) and works offline (fonts and
  Chart.js degrade gracefully to a system font stack and an inline "charts unavailable" message).
- **Extent HTML is off by default.** Enable it with `-Dreport.extent=true` when you specifically want the Extent tree.

A suite whose blocks cover several apps of one tenant writes to `<tenant>-mixed/` instead of `<tenant>-<app>/`
(`<tenant>` is the module folder `tenants/<tenant>`; reports of every app of a tenant share its `ExtentReports/`).
Load runs are separate: `tenants/<tenant>/ExtentReports/<tenant>-<app>/load/<run>/` with its own `report.html` (see
`framework/framework-load`).

---

## 2. The run model (what the JSON holds)

`reporting/json/models/` — serialized to `runJson/<run>.json`:

- **`RunModel`** — `runId`, `startedAt`/`finishedAt`, `status` (`RUNNING` / `COMPLETED` / `HALTED`), `environment`
  (tenant, app, env, mode, browser, network, suite), `summary` (counts), `tests[]`, `schemaVersion`.
- **`TestModel`** — `testId` (the `@TestInfo` id), `name`, `description`, `className`/`methodName` (source link),
  `module`/`type`/`severity`/`category`/`tags`, `dataSet`, `status`, `durationMs`, `retryCount`, `isFlakyCandidate`,
  `eligible`/`exclusionReasons` (coverage), `failureType`/`failureMessage`/**`stackTrace`** (full, for line-wise
  debugging), `steps[]`, `apiCalls[]`, and `apiCallsObserved`/`apiCallsTruncated` (size cap).
- **`StepModel`** — `name`, `status` (the log level — see §5), `details`, `timestamp`, `thread`.
- **`ApiModel`** — `url`, `method`, `statusCode`, `durationMs`, `type` (XHR/Fetch/REST/…), `timestamp`, `browser`,
  `isError`, `isSlow`, `responseMessage`, `correlationId`, and **`stepIndex`** (the step the call fired in).

The flat `steps[]` and `apiCalls[]` stay the single source of truth; the report nests calls under steps using
`stepIndex` and timestamps — nothing is duplicated.

---

## 3. How it is built (pipeline + crash-safety)

```
@Test logs ──(LoggerUtils)──► ReportLogSink ──► StepModel (+ Extent node if enabled)
browser XHR/Fetch ──(ApiResponseListener)──► ApiModel[]   REST calls ──(ApiEvidence)──► ApiModel[] (type REST)
ExtentReportListener  onTestStart/Success/Failure/Skipped
   ├─ builds the TestModel from @TestInfo + dataset + run identity
   ├─ budgets API calls (framework.report.maxApiCallsPerTest), correlates each to its step
   ├─ on failure: classifies (FailureClassifier) and captures the full stack trace
   └─ a browser HTTP 500 flips a "passed" test to FAILED (strict backend signal)
RunAggregator  authoritative RunModel (recomputes the summary from the test map each snapshot)
JsonWriter     atomic snapshot after every test + every 10s + on shutdown (tmp file → ATOMIC_MOVE)
onFinish / shutdown hook  → InsightsGenerator (insights.html) + RunCoverage + TestSummary.xlsx + evidence artifacts
```

Crash-safety: the run JSON is written with a temp file and an atomic move, so it is never half-written; it is flushed
after every test and on a 10-second timer, so the on-disk model is always current. See §7 for halt behaviour.

---

## 4. Reading `insights.html`

- **Theme** — light by default, with a **sun/moon segmented toggle** (top right); the choice is remembered and the
  charts re-colour live.
- **Headline** — a status dot + one plain sentence ("188 of 200 passed, 7 failed, 2 skipped").
- **Setup problems banner** - when tests never started because their setup failed (a missing secret, a refused device
  registration, a browser that did not start), a banner above the KPIs lists each cause once with the tests it stopped, the
  headline dot turns amber instead of green, and every such skipped test opens with its cause on its card. The same text is
  in `runJson` (`failureType` `SKIPPED_SETUP_FAILURE`, `failureMessage`) and in the Excel summary. A skipped test with any
  other recorded reason (a failed dependency, a skip message) shows that reason on its card too.
- **Tabs** (progressive disclosure):
  - **Overview** — verdict, KPI cards (click a card to jump to those scenarios), and "Needs attention" failure groups
    (click a failure to open that scenario).
  - **Scenarios** — one collapsible panel per executed test: metadata + source, data set, failure block **with the full
    stack trace**, the page's **browser console errors** (failed UI tests, Chrome and Edge), screenshot (lightbox), and
    the **step timeline**. Each step is a log line
    `1  2026-12-15 14:32:46 [main] INFO  message` with a colour-coded level tag (§5); API calls are nested under the step
    that fired them. Search + status filters (with counts), Expand/Collapse all, and an empty-state Reset.
  - **Analytics** — pass pie, failure categories, and module/type/severity/category bars (integer axes for counts).
  - **API Health** — a health-score banner (score + Total/Browser/REST/Errors/Avg/P95) and a table of **every captured
    call** with a search box and **All / Errors / Slow** filters, HTTP method, status, response time, scenario link and
    correlation-id copy.
- Rows the report **inserts** (not logged by the test) — grouping rows and notes — are styled distinctly (dashed indigo
  left border, a `framework` tag) so they are never mistaken for test logs.

---

## 5. Log levels and their visual treatment

Each `LoggerUtils` method maps to a level the report renders as a coloured tag in the step timeline:

| Method | Level tag | Colour |
|---|---|---|
| `info` / `infoText` / `infoBlock` | `INFO` | indigo |
| `debugger` (only when debugger mode is on) | `DEBUG` | teal |
| `warn` | `WARN` | amber |
| `error` | `ERROR` | red |
| `pass` | `PASS` | green |
| `fail` | `FAIL` | red |
| `positiveFlow` | `FLOW` (bold) | green |
| `negativeFlow` | `FLOW` (bold) | red |
| `bold` | `FLOW` (bold) | neutral |

`debugger(...)` logs are captured in the report **only when the run is in debugger mode** (the same gate as the
console), so they add no noise to normal runs.

---

## 6. Size control

A chatty UI test can make hundreds of network calls, so the report is bounded by design:

- **Capture is API-only by default** (XHR + Fetch); static resources are opt-in via `-Dreport.network.log.types=ALL`.
- **Success response bodies are dropped** at capture; only error/slow calls keep a (masked, capped) body.
- **Per test, calls are capped** at `framework.report.maxApiCallsPerTest` (default 120); error and slow calls are kept
  first, and `apiCallsObserved`/`apiCallsTruncated` record what was dropped.
- Stack traces are captured for **failures only**, masked and capped.

Measured for a realistic 200-test run (30 steps, ~40 calls/test, ~10% failures): `run.json` ≈ 2.2 MB and
`insights.html` ≈ 2.4 MB (each gzips to well under 100 KB). Screenshots (failures only) are the main variable.

---

## 7. If a run is halted

- **Graceful stop** (Ctrl+C, cancelled `mvn`, SIGINT/SIGTERM): the JVM runs the shutdown hook, which marks the run
  `HALTED`, writes the final JSON, and **generates `insights.html` (with a "Suite Execution Halted" banner), the Excel
  and the Extent HTML** for everything finished so far. You get a complete report.
- **Hard kill** (SIGKILL, "End task", crash, power loss): shutdown hooks do **not** run, so the rendered files are not
  produced — but the **`runJson/<run>.json` survives intact** (atomic write + per-test/10s flush). Regenerate the
  dashboard from it:

  ```powershell
  mvn -q -pl framework/framework-core exec:java "-Dexec.mainClass=com.web.automation.reporting.ReportRegenerator" "-Dexec.args=tenants/<tenant>/ExtentReports/<tenant>-<app>/<timestamp>"
  ```

  `ReportRegenerator` re-renders `insights.html` from the surviving JSON without re-running any test. (The Excel and
  Extent HTML are built from the live in-memory run and cannot be rebuilt after the process is gone; the run JSON
  remains the source of truth.)

---

## 8. Configuration reference

| Key / property | Default | Effect |
|---|---|---|
| `framework.report.maxApiCallsPerTest` (`framework.yml`) | `120` | Per-test API-call cap; `0` = unlimited |
| `framework.slowApiThresholdMs` (`framework.yml`) | `200` | Response time at/above which a call is "slow" |
| `-Dreport.network.log.types` | `API` | `API` (XHR+Fetch) or `ALL` (also script/css/image/font/…) |
| `-Dreport.extent` | `false` | Generate the Extent `AutomationReport.html` as well |
| `-Dreport.root.dir` / `-Dreport.filename` / `-Dreport.title` / `-Dreport.name` | — | Extent output location/titles |

---

## 9. Where the code lives

- `framework-core/.../reporting/analytics/` — `InsightsGenerator` (the dashboard), `RunCoverage`, `ApiCallBudget`,
  `ApiStepCorrelator`, `SlowApiThreshold`.
- `framework-core/.../reporting/extent/` — `ExtentReportListener` (the orchestrating TestNG listener), `ExcelTraceRowBuilder`.
- `framework-core/.../reporting/json/` — `RunAggregator`, `JsonWriter`, `FailureClassifier`, `models/`.
- `framework-core/.../reporting/ReportRegenerator.java` — rebuild `insights.html` from a surviving `runJson/`.
- `framework-ui/.../network/ApiResponseListener.java` — browser XHR/Fetch capture (method, timing, body, correlation id).
- `framework-api/.../report/` — REST call evidence + `ApiTrace.xlsx`.
