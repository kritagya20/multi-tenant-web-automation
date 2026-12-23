# tenants

The tests themselves. Each tenant (a company or product you test) is **one Maven module**, `tenants/<tenant>`, that
holds the tenant's shared code and every one of its apps. This page explains how to add one, what goes in it, and how to
run its suites. [`portfolio-site`](portfolio-site) is a working tenant to copy from; the root README walks through it. The rules for the code itself are in
[`CONTRIBUTING.md`](../CONTRIBUTING.md).

The examples below use a fictional tenant `acme` with two apps, `shop` (a storefront) and `admin` (a back office).

## Contents

1. [Tenants and apps](#1-tenants-and-apps)
2. [Inside a tenant module](#2-inside-a-tenant-module)
3. [Suites and Maven profiles](#3-suites-and-maven-profiles)
4. [Running tests](#4-running-tests)
5. [Automating a new screen](#5-automating-a-new-screen)
6. [Adding things](#6-adding-things)
7. [Secrets](#7-secrets)

## 1. Tenants and apps

A tenant module depends on `framework-ui` and/or `framework-api`. One class path serves a test that spans apps (a
cross-app journey, a mixed troubleshoot run). Everything an app owns is still kept apart by name:

| What | Where in `tenants/<tenant>` |
|---|---|
| Java | `com.web.automation.cross_platform` (code shared by the apps of the tenant), `com.web.automation.<tenant>_<app>` |
| config | `src/main/resources/config/<tenant>/tenant.yml`, `config/<tenant>/<app>/` |
| test data | `src/test/resources/testData/<tenant>_<app>/<feature>/<ClassName>.json` |
| SQL, schemas | `src/test/resources/queries/<app>/<feature>/*.sql`, `schemas/<app>/<feature>/*.json` (Java names the full path, e.g. `"queries/shop/orders/fetch_order_row.sql"`) |
| suites | `src/test/resources/<tenant>-<app>-*.xml`, and one `<tenant>-troubleshoot.xml` for every app (each block sets `app`) |
| load setups | `src/load/<app>/` |
| reports | `tenants/<tenant>/ExtentReports/<tenant>-<app>/`; a suite with blocks of several apps reports to `<tenant>-mixed/` |

**Package rule.** Code that every app of one tenant shares (a browser session, an API login, header names) is in
`com.web.automation.cross_platform` of that tenant's module, never in an app package. The package name is the same in
every tenant module; the class names keep the tenant prefix (`AcmeBrowserSetup`) so two tenants never clash. A tenant
with no shared code has no such package.

Nothing checks that one app's code does not import another app's code; keeping the apps apart is the author's and the
reviewer's job.

## 2. Inside a tenant module

`<app_module>` is `<tenant>_<app>`: `acme_shop`, `acme_admin`.

```
tenants/<tenant>/
├─ pom.xml                                            the module and its suite profiles
├─ src/main/java/com/web/automation/<app_module>/    shared code of the app
│  ├─ api/                                           services enum, endpoint enums (read by API and load tests)
│  ├─ constants/                                     <App>TestIds, toast texts, TestStore key classes
│  ├─ helpers/                                       reusable pieces used by two or more features
│  ├─ models/                                        data carriers
│  └─ calculators/                                   expected values: pure maths and rule verdicts
├─ src/main/resources/config/<tenant>/<app>/         app.yml, env/<env>.yml
├─ src/test/java/com/web/automation/<app_module>/
│  ├─ ui/<feature>/                                  the tests only: <Feature>Test, <Feature>NegativeTest
│  │  └─ pages/                                      everything the tests use: <Feature>Page, Actions, Flow, TableData, DatabaseService
│  └─ api/<feature>/                                 the tests only: <Feature>ApiTest, <Feature>ApiSecurityTest
│     └─ pages/                                      <Feature>Endpoints, ApiFlow, ApiValidator
├─ src/test/resources/
│  ├─ <tenant>-<app>-testng.xml, ..., <tenant>-troubleshoot.xml   suites
│  ├─ testData/<tenant>_<app>/<feature>/<ClassName>.json
│  ├─ queries/<app>/<feature>/*.sql                   read-only SQL (shared with the load tests)
│  └─ schemas/<app>/<feature>/*.json                  API response schemas
├─ src/load/<app>/                                    load tests (TypeScript and k6; Maven does not compile it)
├─ .taf-secrets.yml                                   secrets (git-ignored)
└─ ExtentReports/                                     reports of local runs (git-ignored)
```

- Test classes use the same `com.web.automation.<app_module>` prefix as the main code, so a class name is unique across
  apps that share the class path. Never create `tests.*` or `apitests.*` packages.
- The test-data folder of a class is the **last** segment of its package: `...ui.orders.orderHistory` reads
  `testData/acme_shop/orderHistory/`. A new feature needs no other wiring.
- **Only tests at the top of a feature folder.** Everything else (Page, Actions, Flow, TableData, DatabaseService,
  Endpoints, ApiFlow, ApiValidator, models of that feature) is in its `pages/` subpackage, e.g.
  `ui.orders.orderHistory.OrderHistoryTest` uses `ui.orders.orderHistory.pages.OrderHistoryFlow`. A folder with no tests
  (shared helpers) has no `pages/`.
- UI and API tests of one feature are sister packages: they share data, SQL, the database service and suites.

## 3. Suites and Maven profiles

A Maven profile in the tenant's `pom.xml` picks a suite file (property `testng.suite.file`);
`"-Dtestng.suite.file=<file>.xml"` picks any other one. A typical set per app: `<app>-smoke` (read-only),
`<app>-testng` (regression), plus one `troubleshoot` profile per tenant.

Give no module a default profile: a mistyped `-P` would otherwise only warn and run the default. Without a valid
profile or `-Dtestng.suite.file` the run stops with "Suite file ...${testng.suite.file} is not a valid file".

**A `<test>` block is a journey.** Its classes run in the order they are listed, each class is one step, and its `data`
parameter selects the data case for every class of the block and namespaces the values they hand on. See
`CONTRIBUTING.md`, section *Journeys*.

**The troubleshoot suite** (`<tenant>-troubleshoot.xml`, one per tenant) is where you run a single test or journey
while working. The suite level holds only what every block shares (tenant, network, ...); each block sets its own
`app` and environment. Never comment tests out of the main suites.

**Credentials never go in suite files.** Leave `user` and `password` out of the XML and pass them on the command line
(`"-Duser=..." "-Dpassword=..."`) or from your CI secret store.

## 4. Running tests

```powershell
mvn test -pl tenants/acme -am "-Dframework.skipTests" -Pshop-smoke "-Duser=..." "-Dpassword=..."
mvn test -pl tenants/acme -am "-Dframework.skipTests" -Ptroubleshoot "-Duser=..." "-Dpassword=..."
```

- **Another environment or browser:** `"-Denv=dev"`, `"-Dbrowser=chrome-normal"`.
- **Never `-Dapp`, `-Dmode` or `-Dtenant` with a troubleshoot or cross-app suite:** a `-D` value beats the block
  parameter of every block, so `-Dapp=admin` would run the shop blocks with the admin configuration.
- **A subset of tests:** suite parameters `category`, `type`, `severity`, `roles`, `tags` (comma lists) filter by
  `@TestInfo`; excluded tests are skipped with the reason, and the run ends with one coverage line.

## 5. Automating a new screen

1. **Read the test cases** you were given and list the screen's actions.
2. **Establish the facts before code:** the database columns (from `information_schema`, never guessed) and the
   locators (read the test ids in DevTools).
3. **Plan:** which files, which existing patterns, how each step is verified (toast, grid, database). Get it reviewed.
4. **Write** Page, Actions, Flow, then the test (with its id from the app's `<App>TestIds`), the JSON and the SQL.
5. **Run** it in the troubleshoot suite; verify toast, grid and database.
6. **Fix** at most three times for the same problem; then stop and ask for the right locator or data instead of
   working around it.
7. **Commit** as described in `CONTRIBUTING.md`.

Automate the happy path you were asked for. Negative, boundary, sort and filter tests come only when requested, in
their own class and their own suite blocks.

## 6. Adding things

| To add | Do |
|---|---|
| a tenant | create the module `tenants/<tenant>` (pom with parent `tenants`, depending on `framework-ui` and/or `framework-api`) with `config/<tenant>/tenant.yml`, and list it under `<modules>` in `tenants/pom.xml`. When its apps need a browser session, add a `<Tenant>BrowserSetup extends BrowserSetup` overriding `prepareBrowser`; for API tests an `ApiAuthProvider` implementation (for example `AcmeApiSession`). Nothing is registered with the framework |
| an app | in its tenant module: add `config/<tenant>/<app>/` (`app.yml`, `env/<env>.yml`; the config folder is what makes the app exist), the packages `com.web.automation.<tenant>_<app>`, `testData/<tenant>_<app>/`, `queries/<app>/`, its suites and a profile in `tenants/<tenant>/pom.xml`, and its `<App>TestIds` |
| an environment | add `config/<tenant>/<app>/env/<env>.yml` (copy an existing one) and set the secrets it names; for API tests add `api.services.<name>.baseUrl` per service |
| a backend service | add a constant to the app's services enum (`AcmeShopServices`) and `api.services.<name>.baseUrl` to each environment file |
| a database | add `databases.<name>.*` to the configuration and read it with `Databases.get("<name>")` |
| a test | add the constant to the app's `<App>TestIds`, use it in `@TestInfo(id = ...)`; its data goes to `testData/<tenant>_<app>/<feature>/<ClassName>.json` |
| load tests for an app | copy `framework/framework-load/templates/app-load/` to `tenants/<tenant>/src/load/<app>/` and follow its README |

A minimal environment file:

```yaml
# config/acme/shop/env/stage.yml - non-secret values only; secrets are placeholders
ui:
  baseUrl: "https://stage.shop.example.com/login"
api:
  services:
    shop:
      baseUrl: "https://api.stage.shop.example.com"
databases:
  default: main
  main:
    type: postgres
    host: "db.stage.example.internal"
    port: 5432
    name: "shop"
    user: "read_only_user"
    password: "${secret:ACME_SHOP_STAGE_DB_PASSWORD}"
```

## 7. Secrets

Values are never in git. Put them in `tenants/<tenant>/.taf-secrets.yml` (git-ignored, one `NAME: "value"` line per
secret) or in an environment variable `TAF_SECRET_<NAME>`. A missing key stops the run at start-up and names itself.
Document the keys each tenant needs in that tenant's own README, never their values.
