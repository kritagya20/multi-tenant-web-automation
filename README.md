# multi-tenant-web-automation

A test automation framework for testing many web products ("tenants") from one repository: browser tests and API tests
in Java (TestNG, Selenium), load tests in TypeScript (k6). Every app of every tenant is tested the same way, on top of
one shared framework. What is specific to a product (its pages, logins, business rules) lives in that tenant's module
and never in the framework.

The repository ships with two tenants. [`portfolio-site`](tenants/portfolio-site) tests a React portfolio website end to
end and is the worked example this page refers to. [`droplink`](tenants/droplink/README.md) tests a browser-to-browser
file sharing app, so far its WebSocket server.

This page is the entry point: what is where, how a run works, how to run the example, and the rules you must not
break. Each area has its own README for the details, and [`CONTRIBUTING.md`](CONTRIBUTING.md) holds the rules for
writing code.

## Contents

1. [How the repository is organised](#1-how-the-repository-is-organised)
2. [Prerequisites](#2-prerequisites)
3. [First-time setup](#3-first-time-setup)
4. [Your first runs](#4-your-first-runs)
5. [Rules that protect shared environments](#5-rules-that-protect-shared-environments)
6. [How a test run is described](#6-how-a-test-run-is-described)
7. [Where results go](#7-where-results-go)
8. [Worked example: the portfolio-site tenant](#8-worked-example-the-portfolio-site-tenant)
9. [Known limitations](#9-known-limitations)
10. [Where to read next](#10-where-to-read-next)

## 1. How the repository is organised

Three layers. A layer may use the one below it, never the one above, and the framework never names a tenant.

```
multi-tenant-web-automation/
├─ framework/                      shared, tenant-free code
│  ├─ framework-core/              configuration, run context, database, test data, reports, logging
│  ├─ framework-ui/                Selenium: browser, actions, locators, waits, tables, viewport, network
│  ├─ framework-api/               REST: client, requests, validation, security checks, API evidence
│  └─ framework-load/              k6 load engine (TypeScript, not a Maven module)
├─ tenants/                        one Maven module per tenant (see tenants/README.md)
│  ├─ portfolio-site/              the example tenant
│  └─ droplink/                    browser-to-browser file sharing
├─ pom.xml                         parent and aggregator: module list, every third-party version
└─ CONTRIBUTING.md                 the rules for writing code here
```

| Layer | What lives there | Example |
|---|---|---|
| **framework** | everything that is the same for every app | how a click retries, how a request is logged, how a query stays read-only |
| **tenant** (module `tenants/<t>`; code shared by its apps: package `com.web.automation.cross_platform`) | how a company's apps behave | a tenant's device registration or API login |
| **app** (package `com.web.automation.<t>_<app>` in `tenants/<t>`, with `-` written `_`) | the tests of one app: pages, flows, tests, data, SQL, suites, config, load setup | `portfolio_site_portfolio` |

**What happens in a run.** A Maven profile picks a TestNG suite file. For each `<test>` block of the suite the
framework's listener reads the block's parameters (`tenant`, `app`, `env`, `mode`, ...), loads that app's layered
configuration, and fails the block before a browser opens if anything is missing or wrong. UI test classes extend
`BrowserSetup`, which opens the browser at the app's `ui.baseUrl` before each test and closes it after. A test reads
its data from its own JSON file, drives the app through a Flow, and checks results with `Verify`, which logs every
check. The reporting listeners collect every step, check and screenshot into one report folder per run.

**Inside a test: four classes per feature.** `Page` holds locators only, `Actions` does one thing on the page per
method, `Flow` strings actions together into what a user does and holds the checks, and the `Test` reads data and
calls the flow. [`CONTRIBUTING.md`](CONTRIBUTING.md) section 2 explains why; section 8 below shows a real one.

The framework exposes extension points instead of knowing tenants:

| Extension point | Where | Use it for |
|---|---|---|
| `BrowserSetup#prepareBrowser(driver, run)` | framework-ui | seeding a session (localStorage, cookies) before the first page loads |
| `ApiAuthProvider` | framework-api | the headers a backend needs (bearer token, device token, location id) |
| `TestEvidence` (ServiceLoader) | framework-core | adding evidence of your own to the report |
| `framework.ui.testIdAttribute` (config) | framework-ui | the attribute an app puts its test ids in (`data-testid` by default) |
| `BaseLoadAdapter`, `BaseFlow`, `HttpClient` | framework-load | an app's load adapter (preflight, checks after the run, mock), its flows and its requests |

## 2. Prerequisites

| Tool | Version | For |
|---|---|---|
| JDK | 17 or newer | every Java module |
| Maven | 3.9 | build and test runs |
| Chrome | current | UI tests (Firefox or Edge when a suite asks) |
| Node.js | 24 or newer | load tests only |
| k6 | 2.3.0 | load tests only (the load gates refuse another version) |

## 3. First-time setup

Configuration is committed; secrets never are. Each app reads YAML configuration from
`src/main/resources/config/<tenant>/<app>/` in its tenant module, layered as
`framework.yml` → `tenant.yml` → `app.yml` → `env/<env>.yml`, with `-D` and environment-variable overrides on top.

Secrets are written as `${secret:NAME}` and read from an environment variable `TAF_SECRET_NAME` or from a git-ignored
`.taf-secrets.yml` kept in the tenant folder (`tenants/<tenant>/.taf-secrets.yml`). Tests find it by walking up from the
working directory, which Maven's test runner sets to the module folder. A plain `java` command started from the
repository root needs `-Dtaf.secrets.file` or `TAF_SECRETS_FILE`.

```yaml
# tenants/<tenant>/.taf-secrets.yml (never committed)
SHOP_STAGE_DB_PASSWORD: "..."
```

A missing secret stops the run at start-up and names the key. The example tenant needs none: it tests a public site
with no login.

To add your first tenant, follow [`tenants/README.md`](tenants/README.md), section 6.

## 4. Your first runs

Compile everything first. This runs no test:

```bash
mvn -B test-compile
```

Then a tenant's smoke suite, here the example tenant's (it expects the site to be served locally, see section 8):

```bash
mvn test -pl tenants/portfolio-site -am -Dframework.skipTests -Pportfolio-smoke
```

Three things every Maven command needs:
- **`-pl <module> -am`**: pick the module, and let Maven build what it depends on.
- **`-Dframework.skipTests`**: skips the framework's own unit tests, which `-am` would run first.
- **In PowerShell, quotes around every `-D` argument with a dot** (`"-Dframework.skipTests"`), otherwise it is split.

Run another suite with `-P<profile>` or `-Dtestng.suite.file=<file>.xml`. On an app with a login, set the acting user
with `-Duser=... -Dpassword=...`, never in a suite file.

## 5. Rules that protect shared environments

Stage and UAT are usually shared with developers and other testers. These rules are not optional.

1. **Never run `mvn test` without `-pl` and `-P`.** A regression suite creates data on the shared environment; tenant
   modules have no default suite.
2. **Start with the smoke suite.** Smoke suites only read.
3. **The database is read-only, always.** Every query must be one `SELECT`, and every connection is opened read-only.
   Tests that need data create it through the app, never through SQL.
4. **Secrets stay out of git and out of logs.** `.taf-secrets.yml`, `.env` files, credentials in suite XML and real load
   fixtures never get committed; passwords, tokens and keys are masked in every log and report.
5. **Load tests write only to the partitions their data policy allows**, and bigger levels need `-Confirm`.
   Announce a stage load run to the team first.
6. **Do not log in by hand with a user a test is using.** On apps that allow one session per user, the last login wins
   and ends the test's session.

## 6. How a test run is described

Every `<test>` block of a suite says which run it is, and nothing has a default:

| Parameter | Example | Notes |
|---|---|---|
| `tenant`, `app`, `env` | `portfolio-site`, `portfolio`, `local` | `env` needs a file `config/<tenant>/<app>/env/<env>.yml` |
| `mode` | `ui` or `api` | UI and API classes go in separate blocks |
| `browser`, `network` | `chrome-headless`, `normal` | UI blocks only |
| `debugger` | `false` | extra framework logs |
| `user`, `password` | | the acting user; pass on the command line, never in suite files or test data |

Every parameter can be overridden on the command line with `-D<name>=<value>`. A missing or wrong value stops the block
before a browser opens, with one message listing every problem.

**Test data.** Each test class has one JSON file, `src/test/resources/testData/<tenant>_<app>/<feature>/<ClassName>.json`,
with one section per test method. The test names it, so a reader sees where the data comes from:
`TestDataProvider.fromFile("ContactTest.json")`, or `fromFile("CreateVendorTest.json", caseName)` when the section
holds a `cases` list and the suite's `data` parameter picks the case. The name is checked against the class, so a test
can never read another class's file. A wide form maps onto its model in one call: `testData.as(FormData.class, "case")`.
Details: [`CONTRIBUTING.md`](CONTRIBUTING.md) section 4.

## 7. Where results go

One run writes one folder per app, whatever mix of UI and API blocks it had:

```
tenants/<tenant>/ExtentReports/<tenant>-<app>/<yyyy-MM-dd__HH-mm-ss>/
├─ insights.html           pass rate, charts, failure root causes, API health, every test with its steps and calls
├─ TestSummary.xlsx        one row per test, plus the step and call trace
├─ ApiTrace.xlsx           every REST call, masked, with a curl for failed tests (when the run made REST calls)
├─ runJson/<run>.json      the run model everything else is built from
├─ Screenshots/            UI failures
└─ AutomationReport.html   only with -Dreport.extent=true (the Extent tree; insights.html already covers it)
```

A suite whose blocks cover several apps of one tenant writes to `<tenant>-mixed/` instead of `<tenant>-<app>/`.
Load runs write to `tenants/<tenant>/ExtentReports/<tenant>-<app>/load/<run>/`, with an `index.html` of every run.
To read a failure, start in `insights.html`.

The reporting layer is custom; [`REPORTING.md`](REPORTING.md) explains the run model, how `insights.html` is built and
read, the log levels, the size limits, and how to regenerate a report if a run is killed.

## 8. Worked example: the portfolio-site tenant

[`tenants/portfolio-site`](tenants/portfolio-site) tests a single-page portfolio website (React and Vite, published on
GitHub Pages). The site has no login and no backend: its contact form opens the visitor's mail client with a `mailto:`
link, and a daily job writes the visitor count into a static `visitor-stats.json`. So its functional
tests use the UI layer only; there is no API to test. Small load tests visit a locally served build, never GitHub Pages.

### What it covers

| Feature | Test class | What is checked |
|---|---|---|
| Hero | `HeroTest` | the name and typed role line, Explore leads to About, the resume link serves a PDF, a skill tag opens the project that uses it |
| Navigation | `NavigationTest`, `MobileNavigationTest` | the header appears on scroll, every link brings its section to the top; on a phone the menu drawer opens, locks the page, closes and links to every section |
| Theme | `ThemeTest` | the toggle cycles the three themes, and the choice survives a reload |
| About | `AboutTest` | the terminal tabs; on a phone the terminal expands |
| Experience | `ExperienceTest` | every role shows its highlights; on a phone every card opens its own dossier, which closes with Escape and the backdrop |
| Projects | `ProjectsTest` | the carousel buttons and arrow keys step through every project and stop at both ends; each project links to its repository or is marked internal |
| Contact | `ContactTest`, `ContactNegativeTest` | a valid message opens the mail client with the right address, subject and body; the shortest accepted values; every validation rule, and a corrected field clears its message |
| Footer | `FooterTest` | the visitor counter matches the stats file, the file is well formed and fresh, the counter falls back when the file is blocked; the socials dock links |
| Resilience | `NoWebGlTest` | the content renders in a browser without WebGL |
| Console | `ConsoleErrorsTest` | reading the whole page logs no browser console errors, apart from known defects allowed by name in `app.yml` |
| Accessibility | `AccessibilityTest`, `KeyboardAccessibilityTest` | the WCAG 2.1 A/AA rules (axe-core) on the page in each theme, the open phone menu and an open role dossier; the dossier takes keyboard focus, gives it back on Escape, and is announced as a modal dialog |
| SEO and sharing | `SeoTest` | the title and description; one canonical address across the canonical link, share URL, `robots.txt` and sitemap; valid structured data; a share image; a tab icon |

Phone checks run at 390 x 844 with touch, emulated through DevTools (`BrowserViewport`), because a desktop Chrome
window cannot be made narrower than about 500 px. The contact form is tested without sending anything:
`ExternalNavigations` records and cancels the `mailto:` navigation, and the test reads the recorded link.

`NoWebGlTest` fails today, on purpose: the site's three.js background throws when WebGL is unavailable (blocklisted
GPUs, hardware acceleration turned off, some virtual machines), nothing catches the error, and React unmounts the
whole page. The test passes once the background is wrapped in an error boundary or checks for WebGL first.

Two `SeoTest` tests fail on purpose too: the page has no `og:image` (its `twitter:card` asks for a large image), and
no `<link rel="icon">`, so browsers ask for `/favicon.ico` at the server root and get a 404. That 404 is the one
console error `ConsoleErrorsTest` allows, under the name `faviconMissing`.

The accessibility tests all fail today on real defects (low-contrast code text in the solar theme, icon SVGs without
text, a theme button whose name leaves out its visible text, and a dossier that is not a dialog and does not take
focus). Their class
comments list each one; the failure messages give axe's measurements.

### Suites

| Profile | Suite file | Runs against | What |
|---|---|---|---|
| `portfolio-smoke` | `portfolio-site-portfolio-smoke.xml` | local build | one check per section, desktop and phone, and the console check (about 40 s) |
| `portfolio-regression` | `portfolio-site-portfolio-regression.xml` | local build | every test, then the first impression again on slow 3G |
| `portfolio-prod-smoke` | `portfolio-site-portfolio-prod-smoke.xml` | GitHub Pages | the smoke checks, read-only, plus the stats freshness check, the console check and the passing SEO checks |
| `troubleshoot` | `portfolio-site-troubleshoot.xml` | local build | whatever you are working on |

The stats freshness check runs only against production: a local build carries the stats of the day it was built.

### Running it

Build the site and serve the production build (from a clone of the site's repository):

```bash
npm ci && npm run build && npx vite preview --port 4173 --strictPort
```

Then, from this repository:

```bash
mvn test -pl tenants/portfolio-site -am -Dframework.skipTests -Pportfolio-regression
```

The environments are [`env/local.yml`](tenants/portfolio-site/src/main/resources/config/portfolio-site/portfolio/env/local.yml)
(`http://localhost:4173/portfolio-website-react/`) and
[`env/prod.yml`](tenants/portfolio-site/src/main/resources/config/portfolio-site/portfolio/env/prod.yml). The
site puts its test ids in a `test-id` attribute, which
[`app.yml`](tenants/portfolio-site/src/main/resources/config/portfolio-site/portfolio/app.yml) tells the framework.

### Load tests

[`src/load/portfolio`](tenants/portfolio-site/src/load/portfolio/README.md) sends first visits, returning visits and
resume downloads to the local build with k6, and checks that every file arrives complete and in time. It compares builds
on one machine; it does not measure the live site. Its README has the levels and the commands.

### One feature, end to end

The contact form, in
[`ui/contact`](tenants/portfolio-site/src/test/java/com/web/automation/portfolio_site_portfolio/ui/contact):

```java
// ContactPage: locators only, named <section>__<element>_<type>
public final By contact__name_input = contact.input("name");
public final By contact__submit_btn = contact.button("submit");

// ContactTest: data in, one flow, no Selenium
@Test
public void validMessageOpensMailClient() {
    TestData testData = TestDataProvider.fromFile("ContactTest.json");
    String name = testData.getOr("name", () -> TestDataFactory.randomName("Visitor", 5));
    String email = testData.getString("email");
    String message = testData.getString("message");

    LoggerUtils.positiveFlow("Contact form - valid message");

    ContactFlow contactFlow = new ContactFlow();
    contactFlow.submitMessage(name, email, message);
    contactFlow.verifyMailClientOpened(name, email, message);
}
```

`ContactActions` fills each field and clicks Send; `ContactFlow.verifyMailClientOpened` decodes the recorded `mailto:`
link and checks the recipient against the address the page shows, then the subject, the body and the confirmation
toast. The data sits in
[`testData/portfolio-site_portfolio/contact/ContactTest.json`](tenants/portfolio-site/src/test/resources/testData/portfolio-site_portfolio/contact/ContactTest.json),
one section per test method. The test id, `PORTFOLIO-SITE-PORTFOLIO-CON-UI-001`, is declared once in
[`PortfolioTestIds`](tenants/portfolio-site/src/main/java/com/web/automation/portfolio_site_portfolio/constants/PortfolioTestIds.java).

## 9. Known limitations

- **Tenants live inside this repository** (Maven reactor); the framework is not yet published as a versioned artifact.
- **The framework has few unit tests of its own**; it is exercised mostly through tenant suites.
- **Parallel runs are not supported**: the report and the test-data store hold one run per JVM.
- **Browsers are local only**: no Selenium Grid or cloud browser provider yet.
- **DevTools features are Chrome and Edge only** (viewport emulation, network throttling and blocking, scripts before
  page load). The bundled DevTools bindings may lag the installed Chrome, which logs a version warning; the commands
  used here are stable across versions.
- **Databases**: PostgreSQL only.
- **One login at a time per user** on apps that enforce single sessions: an API suite and a UI suite with the same user
  cannot run together.
- **Load runs have no test id**; they are identified by their run id. The one-command load wrapper (`perf.ps1`) is
  PowerShell; on macOS and Linux the export, run and cleanup are three commands (see the framework-load README).
- **Some UI waits still use short fixed sleeps** inside `framework-ui` (dropdowns, inputs); they are being replaced.

## 10. Where to read next

| You want to | Read |
|---|---|
| write a test: where each piece of code goes, naming, data, logging | [`CONTRIBUTING.md`](CONTRIBUTING.md) |
| add a tenant or an app, suites, profiles, environments | [`tenants/README.md`](tenants/README.md) |
| understand configuration, the database, test data, test ids, reports | [`framework/framework-core/README.md`](framework/framework-core/README.md) |
| understand the reporting layer in depth | [`REPORTING.md`](REPORTING.md) |
| drive the browser: actions, locators, dropdowns, waits, tables | [`framework/framework-ui/README.md`](framework/framework-ui/README.md) |
| call and check an API: requests, auth, validation, security | [`framework/framework-api/README.md`](framework/framework-api/README.md) |
| run or extend load tests | [`framework/framework-load/README.md`](framework/framework-load/README.md) and [`framework/framework-load/templates/app-load/README.md`](framework/framework-load/templates/app-load/README.md) |
