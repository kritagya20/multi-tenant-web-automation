# Contributing

The rules for writing code in this repository. They exist so that every app is tested the same way, a test that fails
points at the real cause, and anyone can open any module and find their way. The short, binding version is
[`AGENTS.md`](AGENTS.md); this file explains each rule. The worked examples are the two tenants in `tenants/`:
`portfolio-site` (a React portfolio, UI and load tests) and `droplink` (a browser-to-browser file transfer app, UI and
WebSocket API tests).

## Contents

1. [The five-minute version](#1-the-five-minute-version)
2. [Where code goes](#2-where-code-goes)
3. [Naming](#3-naming)
4. [Test data](#4-test-data)
5. [Writing a test class](#5-writing-a-test-class)
6. [Journeys: tests that build on each other](#6-journeys-tests-that-build-on-each-other)
7. [Verification](#7-verification)
8. [Working with the browser](#8-working-with-the-browser)
9. [Logging](#9-logging)
10. [API tests](#10-api-tests)
11. [Load tests (k6)](#11-load-tests-k6)
12. [k6 naming](#12-k6-naming)
13. [k6 logging](#13-k6-logging)
14. [All three side by side](#14-all-three-side-by-side)
15. [Before you commit](#15-before-you-commit)

## 1. The five-minute version

1. **Each file has one job**: `Page` finds, `Actions` touches, `Flow` orders the steps and holds the checks, `Test`
   reads its data and calls the flow.
2. **Names follow the patterns** below: locator fields `<section>__<element>_<type>`, classes `<Feature><Role>`, test
   ids `<TENANT>-<APP>-<MODULE>-<TYPE>-<NNN>`.
3. **Data flows one way**: JSON, then the test, then the flow. Flows and actions have no defaults. In the JSON, `null`
   means generate, `""` means empty, a value means use it.
4. **Secrets never enter git**: credentials come from the command line or a git-ignored `.taf-secrets.yml`.
5. **Never `Thread.sleep`**, never a raw `Assert` for a value, never a fallback search around a broken locator.
6. **The framework logs for you**: pass a label to `clickBtn`, `enterData`, `Verify`; do not log again.
7. **Positive and negative tests live in separate classes**: `<Feature>Test` and `<Feature>NegativeTest`.
8. **A test that finds a real defect stays red** and names the defect in its class comment.
9. **Framework changes are committed alone**; a feature's files are committed together; every commit builds.

## 2. Where code goes

A test builds the **expected** value, reads the **actual** value and compares them. Every file type has one job in that
picture.

| File | Answers | Holds | Does not hold |
|---|---|---|---|
| `<Feature>Page` | Where is it? | `public final By` locator fields | logic |
| `<Feature>Actions` | How do I touch one thing? | one method per gesture (click, type, read, wait for a state) | assertions, business decisions |
| `<Feature>Flow` | What does the user do? | Actions calls in the order a person would make them, and the checks | locators, default values |
| `helpers/<Noun>` (`src/main`) | A reusable piece used by 2+ features | one thing per file (`PageScroll`, `InviteLink`) | steps of one feature |
| `models/`, `constants/` (`src/main`) | What shape, what fixed text? | records, test ids, expected messages | logic |
| `<Feature>Test`, `<Feature>NegativeTest` | What is the story? | data, flow calls | locators, waits, maths |

In a feature folder **only the tests sit at the root**; Page, Actions and Flow (and for API features the `ApiFlow`) are
in the folder's `pages/` subpackage: `ui.contact.ContactTest` calls `ui.contact.pages.ContactFlow`. A folder with no
tests (shared steps such as `ui.dialog`) has only `pages/`.

**Rules**

1. A test is a story, about 50 lines at most: data, flow, done. If it grows, move the steps into the Flow.
2. A test calls Flows only. Need an Actions method? Add a one-line Flow method for it.
3. One Actions method is one gesture, about 10 lines. Every `<Feature>Actions` extends `BaseActions<<Feature>Page>`
   with the constructor `super(<Feature>Page::new)`.
4. A Flow reads like the manual test case. Comment only a surprising step, and say why.
5. A helper stays in its feature folder until a second feature needs it. Then it moves to `helpers/<Noun>`.
6. Generic mechanics go in the framework; anything that knows a site goes in the tenant. If you are about to copy code
   from one tenant to another, it belongs in the framework.

**When something breaks, look here**

- click or locator: `Page`, `Actions`
- wrong step order or a wrong check: `Flow`
- wrong expected value: the JSON or `constants/`

## 3. Naming

**Packages.** `com.web.automation.<app_module>.ui.<feature>` for UI tests, `...<app_module>.api.<feature>` for API
tests, and `...<feature>.pages` for everything else of the feature. `<app_module>` is `<tenant>_<app>` with `-` written
`_` (`portfolio_site_portfolio`, `droplink_web`). Never `tests.*` or `apitests.*`.

**Classes** are `<Feature><Role>`: `ContactPage`, `ContactActions`, `ContactFlow`, `ContactTest`,
`ContactNegativeTest`; for APIs `<Feature>ApiFlow`, `<Feature>ApiTest`, `<Feature>ApiNegativeTest`. Class names are
unique within an app.

**Page object fields** are `<section>__<elementName>_<elementType>`:

| Type suffix | Example |
|---|---|
| `_input` | `contact__email_input` |
| `_btn` | `contact__send_btn` |
| `_link` | `footer__github_link` |
| `_modal`, `_drawer` | `experience__dossier_modal` |
| `_txt`, `_label` | `hero__title_txt` |
| `_checkbox`, `_radio`, `_icon` | `terms__accept_checkbox` |

**Test id prefixes.** A test id in the markup starts with the section it belongs to, in camel case (`contact`,
`navbar`). Dialogs extend the prefix with `<action><Entity>Modal` (`orderList__editOrderModal__saveBtn_btn`).
`DynamicLocatorHelper` builds these from the prefix with `TestIdNaming` (see `framework/framework-ui/README.md`).

**Test ids** are `<TENANT>-<APP>-<MODULE>-<TYPE>-<NNN>`, for example `PORTFOLIO-SITE-PORTFOLIO-CON-UI-001`:

| Part | Rule |
|---|---|
| TENANT, APP | the module and app names, upper case |
| MODULE | 2 to 4 letters, one code per feature: `CON`, `NAV`, `A11Y` |
| TYPE | `UI`, `AP` (API) or `LD` (load) |
| NNN | the first digit is the polarity (`0` positive, `1` negative); the last two are the sequence inside the module, from `01` |

- **An id is permanent.** It does not change when a test is renamed, moved or promoted to another suite. A deleted
  test's id is retired, never reused.
- In code an id is a constant of the app's `<App>TestIds` (`src/main/java/.../<app_module>/constants/`), used as
  `@TestInfo(id = PortfolioTestIds.CON_UI_001, ...)`. Change it only there.

**Test data keys** are `snake_case` field names; one section per test method, named like the method.

**Coding standard for tests.**

1. Fail naturally: no up-front data validation or null checks the next line would hit anyway.
2. Plain code first: a plain assignment beats a helper chain.
3. Quiet logs: one milestone per test; never log a successful check or a step the framework already logs.
4. Build what was asked: no extra classes, framework features or validators "for later".
5. Names say what they hold (`expectedTitle`, `inviteLink`).
6. Environment values (base URL, credentials) come from config and the command line, never from JSON.

## 4. Test data

**One file per test class**, `src/test/resources/testData/<tenant>_<app>/<feature>/<ClassName>.json`, one section per
method. There is no shared data file and no fallback: a missing file or section fails the test.

**Name the file in the test**, so a reader sees where the data comes from:
`TestData testData = TestDataProvider.fromFile("ContactTest.json");`. The name is checked: it must be the test class's
own file, so a copied test can never read another class's data. A method that runs once per case uses
`@Test(dataProvider = "jsonCases", dataProviderClass = JsonDataProvider.class)` and a `"cases"` list.

**Data flows one way: JSON, then the test, then the flow.** Flows and actions have no default values and no
`if (value != null)` that skips a step; if a step gets a bad value, it must fail.

| Value | Meaning | Used for |
|---|---|---|
| `"MyValue"` | use exactly this | expected text, a specific input |
| `""` | deliberately empty, never replaced | empty-field negative tests |
| `null` | generate a fresh value in the test (`TestDataFactory`) | unique names, e-mail addresses |

```java
String name = testData.getString("name");
if (name == null) name = TestDataFactory.randomName("Visitor");   // only null generates
```

Never `if (value == null || value.isEmpty())`: that overwrites an intended `""`. Use `testData.isMissing(key)` (never
declared, an authoring bug) and `isNull(key)` (explicit `null`).

**No credentials in test data**, ever; see [`AGENTS.md`](AGENTS.md), section 4.

## 5. Writing a test class

**Positive and negative tests are separate classes.**

| | `<Feature>Test` | `<Feature>NegativeTest` |
|---|---|---|
| covers | what a visitor should be able to do | validation, wrong input, blocked or failing conditions |
| `@TestInfo` | `type = "Positive"`, `tags = {"positive", ...}` | `type = "Negative"`, `tags = {"negative", ...}` |

```java
@TestInfo(id = PortfolioTestIds.CON_UI_001, description = "A valid message opens the mail client", module = "Contact",
          type = "Positive", severity = "Critical", category = "Sanity", tags = {"contact", "positive", "smoke"})
@Test
public void validMessageOpensMailClient() { ... }
```

`description` is the one question the test answers, as a visitor or owner would ask it.

**The browser starts in `@BeforeMethod`.** Never create a page, actions or flow in `@BeforeClass` or in a field
initializer: the driver does not exist yet. Create them inside the `@Test`.

**A test that finds a real defect stays red.** Its class comment names the defect (see `NoWebGlTest` and
`AccessibilityTest`). Never change the system under test, and never weaken the check, to get green.

**Remove scaffolding before you commit.** Checks written while authoring that do not test live behaviour are deleted;
pure logic gets a plain unit test in the framework module instead.

## 6. Journeys: tests that build on each other

1. **A `<test>` block in the suite XML is the journey.** Its `<classes>` run in the order listed. No `dependsOnGroups`.
2. **One class is one step with one `@Test`**, so a journey is composed in XML, not coded.
3. **State is handed on through `TestStore`**, with keys built by a constants class, never concatenated at the call
   site.
4. **Flows return what they observed** (a link, a count), so the test can store it and assert on it.
5. Several browsers in one test (as in Droplink's pairing tests) use the framework's browser sessions, not a journey.

## 7. Verification

**One assertion vocabulary.** Values through `Verify` (`equals`, `equalsIgnoreCase`, `numericEquals`, `present`,
`isTrue`, `isFalse`); it logs and masks for you. Raw `Assert.*` only for a check with no value to compare.

**Quality checks** (console errors, page metadata, accessibility) use the framework's `quality/` classes. Budgets and
allow-lists live in config, and every allow-list entry names the defect it stands for.

**Databases are read-only.** One `SELECT` per query, run in a read-only transaction; test data is created through the
app, never through SQL.

## 8. Working with the browser

- **Framework utilities are static**: `ElementActions.clickBtn(...)`, `DropdownActions.selectSearchableOption(...)`.
- **Never `Thread.sleep()`.** Use `WaitFactory`, `Poll`, `PageSettle.awaitStill` or an explicit condition. Find out
  what the page actually does (an animation, a scroll lock) and wait for that.
- **A failing locator gets a new locator, not a workaround.** No fallback searches or retry heuristics. Read the
  site's markup for its test ids.
- **Lookups inside an element use a relative XPath** (`.//`); `//` searches the whole page.
- **Phone layouts** use `BrowserViewport.set(width, height, true)` and a refresh.

## 9. Logging

- **One milestone per test**: `LoggerUtils.positiveFlow("...")` or `negativeFlow("...")`.
- **No decorative banners** (`===`, `***`, `STEP 1:`).
- **Flows do not narrate.** `ElementActions`, `InputActions`, `DropdownActions`, `Verify` and navigation log
  themselves; do not add "clicked" or "verified" after them.
- `LoggerUtils.warn(...)` for retries and soft skips. See [`REPORTING.md`](REPORTING.md) for how logs render in
  `insights.html`.

## 10. API tests

Same idea, fewer files. The `ApiFlow` makes the calls and holds the checks, the test tells the story.

| File | Answers | Holds |
|---|---|---|
| `<Feature>Endpoints` (enum, `src/main`) | What is the contract? | service, path, methods, auth required |
| `<Feature>ApiFlow` | How do I make the call? | one method per call or exchange: send, validate, return the data |
| `<Feature>ApiTest`, `<Feature>ApiNegativeTest` | What is the story? | data, flow calls |

- REST calls go through the framework's HTTP client; WebSocket servers (Droplink) through its WebSocket client.
- Schemas in `resources/schemas/<app>/<feature>/`, data in `testData/<tenant>_<app>/<feature>/<ClassName>.json`.
- Test ids use type `AP`. Details are in `framework/framework-api/README.md`.

## 11. Load tests (k6)

An app's load setup is `tenants/<tenant>/src/load/<app>/`. Same roles as UI, different folders.

| Folder | Answers | Like in UI |
|---|---|---|
| Java endpoint enum + `definition/steps.ts` | What is the call? Java is the source, `steps.ts` adds only load facts | `Page` |
| `k6/requests/<domain>.requests.ts` | A class with one method per HTTP call; it is given the `HttpClient` | `Actions` |
| `flows/<domain>/` | A class per journey that extends `BaseFlow`: the calls in order, with the correctness checks | `Flow` |
| `flows/shared/` | Small pieces used by several flows | `helpers/<Noun>` |
| `profiles/*.json`, `suites/` | Levels, rates, pass marks, which runs | test data, suite XML |
| `config/` | Fixtures per environment | env config |
| `node/` | Work outside k6: the adapter (extends `BaseLoadAdapter`), preflight, seeding, reconcile, reporting | `DatabaseService` |
| `mock/`, `k6/tools/` | Offline mock server, admin tools | special cases |

Rules:
0. **What stays in an app's `src/load` folder.** Anything with a business link: a cart, an order, a customer, a session or login contract, SQL, report columns, event names, fixtures, profiles. Everything without one is the framework's, so use it and do not copy it: the run init (`core/k6/bootstrap/run-init.ts`), plan, options and summary of a k6 entry (`core/k6/entry/run-plan.ts`), one-shot tool scripts (`core/k6/entry/one-shot.ts`), the HTTP client (`core/k6/http/http-client.ts`), the base classes `BaseFlow` (`core/k6/flow/base-flow.ts`) and `BaseLoadAdapter` (`core/node/project/base-load-adapter.ts`), the offline mock shell (`core/node/infra/mock-server.ts`), the JSON POST, the count comparison, the report row helpers and the tool runner. If you catch yourself copying a file from another app's load folder, it belongs in `framework-load/core` instead.
1. A new call goes in this order: Java endpoint, step in `steps.ts`, request method, flow.
2. A flow calls request methods only, never raw HTTP. `this.require(ok, 'reason')` ends the journey, `this.expect(ok, 'reason')` fails the iteration and goes on; `BaseFlow` records the outcome. Keep it around 100 lines; move shared parts to `flows/shared/`.
3. Rates, durations and thresholds live only in `profiles/*.json`. Correctness checks live in the flow.
4. Anything that touches the DB or runs outside k6 goes in `node/`.
5. Touch `mock/` only when you add a step.
6. Comments say why. No gate or rule codes.
7. What has state or a lifecycle is a class and gets what it needs through its constructor, never from a module variable. Pure calculations stay plain functions.
8. A change to `framework-load/core` comes with a unit test in `framework-load/tests` (`npm test`; k6 modules are replaced by a stand-in).

Commands are in `framework/framework-load/README.md`; the folder list of an app is in its `src/load/<app>/README.md`.

## 12. k6 naming

The name should tell you what a thing is before you open it. Folder names already say where it runs: `k6/` runs inside k6, `node/` runs in Node.

**Files** end with their role.

| Role | Name | Example |
|---|---|---|
| request class | `<domain>.requests.ts` | `orders.requests.ts`, class `OrderRequests` |
| a journey | `<journey>.flow.ts` | `cancel-order.flow.ts`, class `OrdersCancelFlow` |
| metrics | `<app>.metrics.ts` | `shop.metrics.ts` |
| types | `<topic>.types.ts` | `session.types.ts` |
| Node tooling | `<verb>-<noun>.ts` | `check-products.ts` |

**The first word of a function says what it does.**

| Verb | Meaning |
|---|---|
| `get`, `list`, `create`, `update`, `delete` | one HTTP call, only in `*.requests.ts`. Domain verbs (`checkout`, `confirm`, `cancel`) are fine there too. |
| `read` | take a value out of a response (`readOrderTotal`) |
| `pick` | choose from a pool (`pickCustomer`) |
| `check` | a k6 `check()`, returns a boolean |
| `ensure` | a precondition that is safe to repeat (`ensureCartEmpty`) |
| `require` | return a value or throw a message that says what to fix (`requireAuthToken`) |
| `build`, `parse` | pure: construct or convert, no I/O |
| `load`, `write` | read or write a file |
| `run` | an entry point that orchestrates (Node side) |

**Variables** use full words. `i` is the only one-letter name. Put the unit or type in the name: `thinkTimeMs`, `orderTotalCents`, `cartId`, `cartIds`, `retryCount`, `isCartEmpty`. Constants are `UPPER_SNAKE`, types are `PascalCase` (`ShopMetrics`, not `S`).

**Flows** are named domain first: `checkoutHappyPath`, `ordersCancel`, `cartAbandon`. They live in `flows/<domain>/`.

**One name, five places.** A call keeps the same words everywhere. The step is the snake_case of the request method.

| Layer | Example |
|---|---|
| Java endpoint | `OrderEndpoints.CANCEL_ORDER` |
| step (`definition/steps.ts`) | `cancel_order` |
| request method (`OrderRequests`) | `cancelOrder` |
| flow | `ordersCancel`: class `OrdersCancelFlow` in `flows/orders/cancel-order.flow.ts`, exported by `k6/main.ts` as `ordersCancel` |
| metric | `orders_cancelled` |

Every file starts with a one-line role comment, for example `// Flow: one order checked out with a single card payment.` Comments say why. No gate or rule codes.

## 13. k6 logging

One logger, `log` from `core/k6/logging/log.ts`, with the same level names as the UI framework. Never `console.*` (the standards check S18 fails on it). Every line has the same shape, and every message is redacted (tokens, emails, phone numbers) before it is printed:

```
15:17:52.604  FAIL   checkoutHappyPath       shop-1/user-7   reason=get_cart  4 step(s) in 412ms
        drift  first drift at step 3: step get_cart GET /carts/12 answered 422, expected 200 (cid=... rid=...): <message>; the 2 step(s) before it were fine
        trail  1 login 200 12ms | 2 create_cart 201 id=4511 31ms | 3 get_cart 422 9ms <-- first drift
```

`<time>  <LEVEL>  <flow>  <where>  <message>`, then indented detail lines. `<where>` is the session's short label (partition and user) and, like the flow, comes from the framework, never typed by hand.

| Call | Meaning |
|---|---|
| `log.info` | one step or call (printed in steps mode only) |
| `log.pass` | a check or a flow that went as expected (steps mode only) |
| `log.warn` | something unexpected that did not stop the run (retry, soft skip, unexpected response) |
| `log.error` | a unit of work stopped (a crash, an unusable response) |
| `log.fail` | a failed flow or check; written by the framework |
| `log.debug` | extra detail, only with `LOG_DEBUG=1` |
| `log.milestone` | a fact about the run itself: setup, plan, teardown, tool results |

**The framework logs for you**, like `clickBtn` does in the UI. You pass the step or the label, it writes the line:

| You write | It logs |
|---|---|
| a call through `HttpClient` (`this.client.call('create_cart', ...)`) | the step line (method, path, status, ms, id); on an unexpected status a WARN with cid, rid and the server message |
| `verify('label', value, predicate)` | PASS, or a WARN with the observed value |
| `recordEvent('cart_created', { ... })` | a trail entry with its ids and amounts, and the structured event for the report |
| a flow whose `execute()` ends | PASS with the iteration time |
| `this.require(false, 'reason')` or `this.expect(false, 'reason')` in a flow | the FAIL block above and a `flow_failure_trail` event in the run report |
| an exception in a flow | the same FAIL block with the error |

So a flow stays silent: no log call after any of these. Use `log.milestone` for run-level facts and tools, and `log.warn` for a retry or a soft skip.

**Where did it drift?** Every iteration keeps a trail of its calls, checks and events. A FAIL block names the first step that went off (an unexpected status or a failed check) and says how many steps before it were fine. If every call was as expected, it says the flow stopped on its own logic, or that the flow code threw. Use the `cid` to find the same request in the backend logs.

**Modes.** Smoke levels (L0) log every step. Load levels run in quiet mode: run facts, warnings, failures and one progress line every 30 seconds (iterations and active VUs of the whole test). The CLI picks the mode from the level. Override in the shell: `LOG_MODE=steps` or `quiet`, `LOG_DEBUG=1`, `LOG_PROGRESS_SECONDS=60`. In quiet mode only the first `logUnexpectedPerVu` (profile `http`, default 5) failures per VU get a block; `flow_failure` still counts every one.

**Where it ends up.** The console, `k6.log` in the report folder, the `flow_failure_trail` events of the run report, and at the end of a run the CLI prints "Where it drifted" with the first three failed iterations. The `mock/` and `node/` folders are Node code and are not covered by S18.

## 14. All three side by side

| Question | UI | API | k6 |
|---|---|---|---|
| Where is it? | `Page` | `Endpoints` | `steps.ts` + Java enum |
| Do one thing | `Actions` | `ApiFlow` method | `k6/requests` |
| Check the response | `Flow` | `ApiFlow` | `check()` in the flow |
| The story | `Test` | `ApiTest` | `flows/<domain>` + profile |
| Data | JSON | JSON | `profiles/` + `config/` |

## 15. Before you commit

1. **Compile**: `mvn -B -o clean test-compile`; framework unit tests if you touched the framework; `npm run check` in
   `framework/framework-load` if you touched it.
2. **Run the affected suite** (the troubleshoot suite while working, smoke or regression before committing) and read
   its report.
3. **Remove authoring scaffolding** (section 5) and anything left commented out.
4. **Commit in the right groups:**
   - framework changes on their own, one commit per concern (`feat(ui): add a window resize action`), never together
     with tenant code;
   - one feature's files together: page, actions, flow, tests, suite XML, JSON (`test(contact): add the form tests`);
   - a commit must build on its own.
5. **Message format:** [Conventional Commits](https://www.conventionalcommits.org): `<type>(<scope>): <summary>`, lower
   case, imperative, no full stop, at most 72 characters. Types: `feat`, `fix`, `refactor`, `test`, `docs`, `chore`,
   `build`, `ci`. The scope is the framework module (`core`, `ui`, `api`, `load`, `report`) or the feature. A body,
   when needed, says why.
6. **Nothing secret, nothing local:** `.taf-secrets.yml`, `.env`, load pools, reports and screenshots stay out (they
   are git-ignored; check `git status` anyway).
