# framework-core

The shared, tool-free library under every test: how a run is described and configured, how the database is read, how
test data is loaded, how results are reported and logged. It has no Selenium and no REST library; those are
`framework-ui` and `framework-api`. It names no tenant.

## Contents

1. [Packages](#1-packages)
2. [The run: parameters and context](#2-the-run-parameters-and-context)
3. [Configuration and secrets](#3-configuration-and-secrets)
4. [Database](#4-database)
5. [Test data](#5-test-data)
6. [Passing state between tests](#6-passing-state-between-tests)
7. [Test ids and test metadata](#7-test-ids-and-test-metadata)
8. [Assertions](#8-assertions)
9. [Logging](#9-logging)
10. [Reports](#10-reports)
11. [Extension points](#11-extension-points)

## 1. Packages

All under `src/main/java/com/web/automation/`:

| Package | Holds |
|---|---|
| `core/config/` | layered configuration (`Config`, `ConfigLoader`, `ConfigValidator`), secrets and placeholders, `SecretText` (the one masking rule) |
| `core/context/` | the run: `RunParameters`, `RunContext`, `RunContextHolder` (one per `<test>` block, thread safe) |
| `core/annotation/` | `@TestInfo` |
| `core/export/` | `ConfigExporter`: the resolved configuration for load tests |
| `database/` | `Databases`, `DatabaseAccessor`, `QueryExecutor`, pools, dialects, the read-only guard, parameter binding |
| `data/` | test-data loading (`TestDataProvider`, `TestData`, `JsonDataProvider`) |
| `reporting/` | Extent, JSON run model, insights, Excel; `evidence/` is the hook UI and API use to add screenshots and calls |
| `test_setup/` | `CoreSetup` (binds the run of each block), `ExecutionContextSetup` |
| `utils/` | `LoggerUtils` and log sinks, `Verify`, `DbAssertions`, `TestDataFactory`, waits (`Poll`, `Pause`), date and data helpers |

## 2. The run: parameters and context

Each `<test>` block of a suite describes one run: `tenant`, `app`, `env`, `mode` (`ui` or `api`), `debugger`, and for UI
`browser` and `network`. A command-line `-D<name>=<value>` wins over the suite XML. **There are no defaults**:
`CoreSetup` validates the block before anything starts and fails with one message listing every problem; the block's
tests are then skipped, so the report shows one failure per block.

The result is one immutable `RunContext` per block. New code reads it with `RunContextHolder.current()`:

```java
RunContext run = RunContextHolder.current();
String baseUrl = run.config().require("ui.baseUrl");
```

Test logins (`user`, `password`) are ordinary suite parameters, read in `@BeforeClass`; they are never part of the run
context and never in test data.

## 3. Configuration and secrets

Values are merged from these layers, lowest precedence first:

| # | Source | Lives in |
|---|---|---|
| 1 | `config/framework.yml` | this module (framework tuning) |
| 2 | `config/<tenant>/tenant.yml` | the tenant module (`tenants/<tenant>/src/main/resources`) |
| 3 | `config/<tenant>/<app>/app.yml` | the same tenant module |
| 4 | `config/<tenant>/<app>/env/<env>.yml` | the same tenant module |
| 5 | environment variable `TAF_<TENANT>_<APP>_<ENV>_<KEY>` | your shell or CI (key upper-cased, other characters become `_`) |
| 6 | system property `-Dtaf.<key>` | the command line |

Keys are dotted paths: `ui.baseUrl`, `api.services.<name>.baseUrl`, `databases.<name>.host`, `auth.deviceToken.url`,
`app.*`, `framework.*`. Read them with `config().require(key)`, `get(key)`, `service(name)` or `database(name)`.

**Secrets.** YAML files are committed and never hold a secret. A secret is written as `"${secret:NAME}"` and read from
the environment variable `TAF_SECRET_NAME` or from a line `NAME: value` in `.taf-secrets.yml` (git-ignored; found by
walking up from the working directory, or named with `-Dtaf.secrets.file` / `TAF_SECRETS_FILE`). `"$${"` writes a literal
`${`. At start-up the whole configuration is checked (required keys, URLs, ports, database passwords), and every problem
is reported at once.

This is the only configuration path: there are no `.properties` files, no `ConfigReader` and no `platform` parameter.
A suite that still sets `platform` fails at start-up with a message naming `tenant` and `app`.

## 4. Database

```yaml
# config/<tenant>/<app>/app.yml or env/<env>.yml
databases:
  enabled: true                 # the one switch; false makes every query fail fast with a clear message
  default: main                 # what DatabaseAccessor() uses
  main:
    type: postgres
    host: "..."
    port: 5432
    name: "shop_stage"
    user: "read_user"
    password: "${secret:ACME_SHOP_STAGE_DB_PASSWORD}"
    sessionSettings:            # applied once per pooled connection (row-level security)
      app.tenant_id: "1"
```

- **Read-only, twice.** Every query must be a single `SELECT`, `WITH`, `VALUES`, `SHOW`, `EXPLAIN` or `TABLE`
  statement, and every query runs in its own `BEGIN READ ONLY` transaction that is rolled back, so the server refuses
  writes as well. Still give the configured user `SELECT` rights only: a read-only transaction does not stop every side
  effect (advisory locks, `dblink`).
- **SQL lives in files**, `src/test/resources/queries/<app>/<feature>/<name>.sql`, with `:name` parameters. They are bound,
  never pasted into the SQL. `bindList(name, values)` supports `IN (:name)`. A parameter only compared with `IS NULL`
  has no type for the server: write `CAST(:name AS <type>) IS NULL`.
- **Waiting is explicit.** `getRow`, `getSingleValue` and `getObject` wait for the row (up to 7.5 s,
  `framework.database.awaitRow.timeoutMs`), then fail naming the file and the parameters. `getRows` reads once. For
  anything else use `QueryExecutor.awaitRows(...)` or `Poll.until(...)`.
- **Entry points.** `new DatabaseAccessor()` for the default database, `Databases.get("reporting")` for another database of
  the run, `Databases.get("acme", "admin", "uat", "main")` for another tenant, app or environment.
- **Pools.** One pool per database per JVM, closed at the end of the suite.

```java
Map<String, Object> row = new DatabaseAccessor().getRow("queries/shop/orders/fetch_order_row.sql",
        Map.of("orderNumber", orderNumber));
```

## 5. Test data

Every test class has its own file, `src/test/resources/testData/<tenant>_<app>/<feature>/<ClassName>.json`, where
`<feature>` is the last segment of the class's package. One section per test method, or a `cases` list:

```json
{
  "sendsAMessage": { "name": null, "email": "visitor@example.com", "message": "" }
}
```

`TestDataProvider.fromFile("<ClassName>.json")` returns the section of the running method as a `TestData`, after checking
that the name is the test class's own file (it fails with the right file otherwise); `fromFile("<ClassName>.json", caseName)`
picks a case from `cases`. `get()` and `get(caseName)` do the same without naming the file.
`@Test(dataProvider = "jsonCases", dataProviderClass = JsonDataProvider.class)` runs the
method once per case. A missing file or section fails the test with the path it looked for.

**Every value has one of three meanings**, and the test decides what to do with it:

| JSON value | Meaning | In the test |
|---|---|---|
| `"MyValue"` | use exactly this | use it |
| `""` | deliberately empty (optional field left out, or an empty-field negative test) | use it as is; never replace it |
| `null` | generate a fresh value at run time | `if (value == null) value = "Auto_" + TestDataFactory.randomString(6);` |

| `TestData` method | Use |
|---|---|
| `getString(key)` | read a value; `null` when the JSON says `null`. The test never passes a default |
| `as(Type.class, notFields...)` | the whole section as a model object (snake_case keys onto fields; `@JsonProperty` for another name); keys that are not fields of the model are named; an unknown key fails |
| `isNull(key)`, `isMissing(key)`, `hasKey(key)` | tell an explicit `null` from a key that was never declared |
| `getStrictString(key)` | read, and fail if the key is missing from the JSON |
| `resolveDropdowns(optionsByKey)` | a copy where each static dropdown key holds the value to select: a value is kept, `null` picks one of its options at random (logged), `""` stays empty |
| `requireKeysDeclared(keys...)` | fail when a key is missing from the JSON |
| `getInt`, `getBoolean`, `getArray`, `getList`, `getMapList` | typed reads |

`TestDataFactory` generates values instead of hard-coding them: `randomString`, `randomName`, `randomNumericString`,
`randomAlphanumeric`, `randomInt`, `randomIntInRange` and `randomEmail` (always on `example.com`).

## 6. Passing state between tests

A journey (several step classes in one `<test>` block) hands values on through `TestStore`:

```java
TestStore.put(OrderKeys.orderNumber(caseName), orderNumber);           // producer
String order = TestStore.getOrNull(OrderKeys.orderNumber(caseName));   // consumer
```

Keys are namespaced `<module>.<case>.<field>` and built by a constants class (`OrderKeys`), never
concatenated at the call site. `putList`, `addToList` and `getList` hold lists. The store is cleared after each suite.

## 7. Test ids and test metadata

Every test method carries `@TestInfo`:

```java
@TestInfo(id = PortfolioTestIds.CON_UI_001, description = "A valid message opens the mail client", module = "Contact",
          type = "Positive", severity = "Critical", category = "Sanity", tags = {"contact", "positive", "smoke"})
```

The id is `<TENANT>-<APP>-<MODULE>-<TYPE>-<NNN>`, for example `ACME-SHOP-BRD-UI-003`, and comes from the app's constants
file in `src/main/java/com/web/automation/<app_module>/constants/`. The format rules are in `CONTRIBUTING.md`. Reports
use the id as the test's key; the framework does not validate it, so two tests with one id merge in the report.

A suite can filter tests by metadata with suite parameters `category`, `type`, `severity`, `roles` and `tags`
(comma lists). An excluded test is skipped with the reason, and the run prints one coverage line at the end.

## 8. Assertions

| For | Use | Methods |
|---|---|---|
| a value from the UI or a calculation | `Verify` | `equalsIgnoreCase`, `equals`, `numericEquals`, `present`, `isTrue`, `isFalse` |
| a database row | `DbAssertions` | `requireRow`, `assertColumnEquals`, `assertColumnNumericEquals`, `assertActiveFlag`, `assertColumnPresent` |

Both log the check in the standard shape, so the caller logs nothing. Plain `Assert.*` is only for structural checks
with no value, such as "the row is present".

## 9. Logging

One logger, `LoggerUtils`, writes the console, `logs/automation.log`, the Extent report and the JSON run model:

| Call | Use |
|---|---|
| `positiveFlow("...")` / `negativeFlow("...")` | one milestone at the start of a test (green or red, upper case) |
| `bold("...")` | an optional short sub-flow label |
| `info`, `warn`, `error`, `pass`, `fail` | normal levels |
| `infoText`, `infoBlock` | text from outside (URLs, payloads, responses): escaped in the report |
| `debugger` | extra lines with class, method and line, only with `debugger=true` |

The framework's actions, assertions and API client already log every interaction. Callers do not log again after them,
and never print decorative banners (`===`, `***`, `STEP 1:`). `LogSinks.use(LogSinks.NONE)` silences the report copy for
high-volume runs.

**Masking.** `SecretText` decides what is secret (names containing password, token, secret, key, identifier, otp, pin,
authorization, cookie, passcode) and masks it in JSON at any depth, URL query values, form fields, typed input and
captured browser calls. The server always receives the real value.

## 10. Reports

One run writes `tenants/<tenant>/ExtentReports/<tenant>-<app>/<yyyy-MM-dd__HH-mm-ss>/` (`<tenant>-mixed` when a suite covers
several apps): `insights.html`, `TestSummary.xlsx`, `ApiTrace.xlsx` (when the run made REST
calls), `runJson/<run>.json` and `Screenshots/`; `AutomationReport.html` too when the run has `-Dreport.extent=true`. Every file is built from the same run model, so they always agree.

- **Badges** (tenant-app, env, mode, browser, network, suite) are collected over all blocks of the run.
- **Per test:** tenant, app, env, mode, test id, steps, attachments, browser and REST calls, failure type and message.
- **Failure types** such as `ASSERTION_FAILURE`, `WAIT_TIMEOUT`, `BACKEND_SERVER_ERROR_500`. A UI test whose page got an
  HTTP 500 fails as a backend failure, even if its own checks passed.
- **Skips say why:** a failed `@Before*` method shows as `SETUP FAILED - <block>: <method>` and its skipped tests carry
  `SKIPPED_SETUP_FAILURE` with the cause (shown on its card and once in the "Setup problems" banner of `insights.html`, and
  in `runJson` and the Excel summary); a test skipped after a failed dependency carries `SKIPPED_DEPENDENCY`.

Listeners to put in every suite: `TestExecutionListener`, `ExtentReportListener`, `ExtentMethodListener`.

## 11. Extension points

| To add | Do |
|---|---|
| a database engine | implement `DbDialect`, register it in `META-INF/services/com.web.automation.database.dialect.DbDialect`, use its name as `databases.<name>.type` |
| report evidence (screenshots, calls, ...) | implement `TestEvidence` (as `BrowserEvidence` and `ApiEvidence` do) |
| a log destination | a `LogSink`, selected with `LogSinks.use(...)` |

Changes to this module are committed on their own, never together with app code (see `CONTRIBUTING.md`).
