# framework-ui

Everything Selenium: starting the browser, finding elements, clicking, typing, selecting, waiting, reading tables and
collecting screenshots and browser calls for the report. App modules build their page objects and flows on it. It
depends on `framework-core` and names no tenant.

## Contents

1. [Packages](#1-packages)
2. [Browser and session](#2-browser-and-session)
3. [Page objects and locators](#3-page-objects-and-locators)
4. [Actions](#4-actions)
5. [Dropdowns](#5-dropdowns)
6. [Waits](#6-waits)
7. [Tables, toasts, dates, files](#7-tables-toasts-dates-files)
8. [Evidence in the report](#8-evidence-in-the-report)
9. [Quality checks](#9-quality-checks)
10. [When a locator fails](#10-when-a-locator-fails)

## 1. Packages

All under `src/main/java/com/web/automation/ui/`:

| Package | Holds |
|---|---|
| `setup/` | `BrowserSetup`: the base class of every UI test class, with the `prepareBrowser` hook for an app's own base class |
| `driver/` | `DriverFactory`, `DriverManager` (one driver per thread) |
| `base/` | `BasePage`, `BaseActions<P>` |
| `actions/` | `ElementActions`, `InputActions`, `DropdownActions`, `MessageAssertions`, `ElementStateQueries`, `FileActions` |
| `locator/` | `DynamicLocatorHelper`, `TestIdNaming`, `TestIdAttribute`, `LocatorBuilder` |
| `wait/` | `WaitFactory`, `WaitType`, `FluentWaitConfig` |
| `table/` | `TableReader`, `TableColumnDefinition` |
| `browser/` | `BrowserActions` (tabs, alerts, page ready, URL), `BrowserFetch` (a request made by the page), `WebSocketRecorder` (the WebSockets a page opens and their messages), `ClipboardRecorder` and `ShareSheetRecorder` (what the page copies or shares), `DevicePreferences` (light or dark device), `ScreenshotUtils` |
| `datetime/` | `DatePickerActions` |
| `network/` | throttling and the browser-call listener |
| `evidence/` | `BrowserEvidence`: screenshots, console errors and captured XHR/fetch calls for the report |
| `quality/` | `ConsoleErrors`, `PageMetadata`, `AccessibilityScan`: checks beyond what a feature does (section 9) |

All action classes are utilities with static methods. Call them statically (`ElementActions.clickBtn(...)`); never
create an instance.

## 2. Browser and session

- **One browser per test method.** `BrowserSetup` starts it in `@BeforeMethod` through `DriverFactory` (driver
  binaries resolved once per JVM) and opens `ui.baseUrl`. The driver does not exist in `@BeforeClass`: create pages,
  actions and flows inside the `@Test` (or in `@BeforeMethod`), never in `@BeforeClass` or a field initializer.
- **Several browsers in one test**, for people who use the app at the same time: `openBrowser("guest")` returns a
  `BrowserSession`, prepared like the first browser and on the same page, sharing nothing with it.
  `session.run(() -> ...)` and `session.call(() -> ...)` do their steps in that browser; everything else works in the
  first one, which is `mainBrowser()`. `BrowserSetup` closes them all. Override `mainBrowserName()` to give the first
  one a name that fits the app.
- **Browser and network** come from the block's `browser` (`chrome`, `firefox`, `edge`, with `-headless` or `-normal`)
  and `network` (`normal`, `slow3g`, `fast3g`, `4g`, `offline`; throttling works on Chrome and Edge).
- **App session.** The framework prepares no session. `BrowserSetup` calls `prepareBrowser(driver, run)` after the
  browser starts and before the first page loads; it does nothing. An app that needs a session overrides it in its
  own base class (for example `AcmeBrowserSetup` in package `com.web.automation.cross_platform` of `tenants/acme`),
  which can seed `localStorage` or cookies through the DevTools protocol. Apps without a session extend `BrowserSetup`
  directly. Never put
  UI-selectable state (a selected location, a branch) in such a script: the page must still render its own selectors.

## 3. Page objects and locators

A page object holds locators only, as `By` fields (resolved when used, so a re-render never leaves a stale element):

```java
public class ContactPage implements BasePage {
    private final DynamicLocatorHelper contact = new DynamicLocatorHelper("contact");

    public final By contact__send_btn = contact.button("send");
}
```

Field names follow `<section>__<elementName>_<elementType>` (types and rules in `CONTRIBUTING.md`). Locators use the
app's test ids wherever they exist.

**The test-id attribute is configuration.** `framework.yml` sets `framework.ui.testIdAttribute: "data-testid"`; an app
whose frontend uses another attribute overrides it in its `app.yml`:

```yaml
framework:
  ui:
    testIdAttribute: "test-id"
```

`DynamicLocatorHelper` reads it from the run, so the same page code works for either attribute.

For screens whose test ids follow the formula `<prefix>__<element>_<type>` (`TestIdNaming`), `DynamicLocatorHelper`
builds the locator instead of a field per element:

```java
DynamicLocatorHelper orders = new DynamicLocatorHelper("orderList");
By addOrder = orders.button("addOrder");                    // //button[@<testIdAttribute>='orderList__addOrder_btn']
By save = orders.forModal("editOrder").button("saveBtn");   // ...orderList__editOrderModal__saveBtn_btn
```

It covers inputs, text areas, file inputs, date pickers, buttons, search boxes, selects, dropdowns, radios, checkboxes,
switches, tabs, cells, headers, modals and breadcrumbs.

## 4. Actions

`BaseActions<P>` is the base of every `<Feature>Actions` class. It creates the page and checks the driver:

```java
public class ContactActions extends BaseActions<ContactPage> {
    public ContactActions() { super(ContactPage::new); }

    public void clickSend() {
        ElementActions.clickBtn(page.contact__send_btn, "Send");
    }
}
```

| Class | Methods |
|---|---|
| `ElementActions` | `clickBtn`, `clickTab`, `clickIcon`, `clickElement`, `selectOption`, `clickByJS`, `hoverOverElement`, `scrollToElement`, `scrollToBottom` |
| `InputActions` | `enterData`, `enterDataCharWise`, `clearInputField`, `clearInputFieldUsingJS` |
| `ElementStateQueries` | `getText`, `getAttribute`, `isEnabled`, `getElementCount`, `isElementPresent` |
| `BrowserActions` | `waitForPageReady`, `refreshBrowser`, `navigateBack`, `switchToTab`, `closeTabs`, `getCurrentPageURL`, `verifyCurrentUrl`, `handleUnexpectedAlert` |

**You pass a label, the framework writes the log.** `clickBtn(element, "Save")` logs the click of the "Save button",
`clickTab(element, "Accepted")` the "Accepted tab", `enterData(input, "Your name", value)` the typed value. Do not log
again after these calls.

**Actions fail loudly.** They wait for the element to be visible and clickable, retry on a stale element or an
intercepted click, and throw after the last attempt. Nothing is logged-and-continued, so a wrong click turns the test
red at the real cause, with a screenshot. Typed passwords, PINs, OTPs and passkeys are logged as `****`. For
other private text (an invitation link) use `InputActions.enterSecret`, which leaves the value out.

## 5. Dropdowns

Pick the method by what the component is:

| Component | Method | Behaviour |
|---|---|---|
| custom searchable select (`div.searchable-select`, a floating menu outside the input) | `DropdownActions.selectFromSearchableSelect(input, name, value)` | clears, types, waits for the loader, picks the matching option |
| standard searchable dropdown (MUI select, tag input, listbox) | `DropdownActions.selectFromSearchableDropdownUniversal(...)` | single or multi select, keyboard fallback |
| native `<select>` | `DropdownActions.selectFromDropdownWithSelectTag(...)` | Selenium `Select` |

How an option is matched: exact text ignoring case first; then an option that contains the value, accepted only when
exactly one does; then a value that contains the option text, again only when exactly one does. Two candidates select
nothing and list them. A single word never matches (`Riverside` never selects `Riverside Park`). A value that is not
offered fails the step and lists what was rendered: fix the data, not the matcher.

Search boxes that search as you type (debounced): never send `ENTER`. Type with `InputActions.enterData`, wait out the
debounce (`FluentWaitConfig.pause(1)`) and the loader, then read the grid.

## 6. Waits

- `WaitFactory.waitFor(element, WaitType.CLICKABLE)` with `CLICKABLE`, `VISIBLE`, `PRESENCE` or `INVISIBLE`;
  `waitForElements`, `waitForCondition` for the rest.
- `FluentWaitConfig.getWait(seconds)`, `shortWait`, `mediumWait`, `longWait`.
- `BrowserActions.waitForPageReady()` after navigation. It waits for the document, the network and the DOM to settle,
  then until no loading indicator from `framework.ui.loaderSelectors` is showing. `framework.yml` lists generic ones
  (`[data-loading]`, `.loading`, `.spinner`, `.loader`); an app adds its own spinner classes in its `app.yml`, or sets
  it to `""` to skip the check.
- `PageSettle.awaitStill(scopeCss, seconds)` before a check that measures what is drawn (an accessibility scan, a
  position, a screenshot): it waits until no finite animation runs and the inline opacity and transform under the scope
  stop changing. Text caught mid-fade has colours a visitor never sees; a scan run then reports false contrast failures.

Never `Thread.sleep()` in test code. A few short fixed sleeps still exist inside this module (dropdowns, inputs) and
are being replaced; do not add more.

## 7. Tables, toasts, dates, files

| Need | Use |
|---|---|
| read or verify a grid row | `TableReader`: `getRowData`, `verifyTableData`, `compareTableData`, `printTableData` |
| a toast or an inline error | `MessageAssertions.verifyToastMsg`, `verifyErrorMsg`: fail on a missing, wrong, timed-out or vanished message |
| a calendar | `DatePickerActions.selectDateFromCalendar`, `selectDateRangeFromCalender`, `selectMonthAndYearFromCalendar` (gives up after 50 month moves) |
| an upload | `FileActions.uploadFile` |


## 8. Evidence in the report

`BrowserEvidence` adds to each test's report entry: on failure, a screenshot (`Screenshots/` of the report folder) and
the errors the page logged to its console (uncaught exceptions, failed loads; Chrome and Edge only, at most 30, masked),
and the browser's XHR and fetch calls (method, URL, status, time, masked bodies up to 2,000 characters). A failure to
collect evidence is logged and never fails a test. With several browsers the screenshot shows them side by side, and
errors and calls carry the browser's name. A page call that answers HTTP 500 fails the test as a backend
failure, even when its own checks passed.

## 9. Quality checks

Checks that ask about the page as a whole rather than one feature. They read; what to require is the app's choice.

| Class | Answers | Notes |
|---|---|---|
| `ConsoleErrors` | did the page log errors? `all()`, `verifyNone(label)` | Chrome and Edge only; `verifyNone` skips elsewhere. Reading empties the browser's log, so read it only through this class (the failure report does) |
| `PageMetadata` | what does the page tell search engines and link previews? `title()`, `meta(name)`, `link(rel)`, `jsonLd()` | reads the document after scripts ran |
| `AccessibilityScan` | does the page meet the automated WCAG 2.1 A/AA rules? `scan(selectors...)`, `verifyNoViolations(label, selectors...)`, `verify(label, findings)` for findings from several scans (one per part of a long page, each taken in view) | axe-core in the page as it is now: bring it into the state to judge and let it settle (`PageSettle`) first; selectors limit the scan to an element (an open dialog). Rules, threshold and allowed rules in config (below) |
| `BrowserFetch` (`browser/`) | what does the site serve next to the page? `get(url)`, `status(url)` | runs `fetch` in the page: same origin, cookies and blocked URLs; `status` skips the body |

Known console errors are allowed in the app's `app.yml`, one regular expression per defect, the key naming it:

```yaml
framework:
  quality:
    console:
      allow:
        faviconMissing: "/favicon\\.ico .*404"   # what the defect is, and which test reports it
```

`AccessibilityScan` reads `framework.quality.a11y.tags` (default WCAG 2.1 A and AA) and `framework.quality.a11y.failOn`
(default `serious`: serious and critical fail, moderate and minor are logged) from `framework.yml`; an app allows a known
violation with `framework.quality.a11y.allow.<rule-id>: "<the defect>"`. Automated rules find part of the problems:
keyboard and focus behaviour need their own tests.

An allowed error is still logged with its defect name. Do not allow an error to get a test green that should name a
defect (AGENTS.md section 4, rule 4): allow it here only when another test already reports it.

## 10. When a locator fails

Most UI failures are a wrong or outdated locator. Do not write fallback searches, DOM walkers or retry heuristics
around it. Find the element in the browser's DevTools, take its `data-testid` (or a short, exact XPath), put it in the
page object, and run again. If the element has no test id, ask the frontend team for one.
