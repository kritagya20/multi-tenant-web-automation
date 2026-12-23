package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.locator.LocatorBuilder;


/**
 * Central helper for every dropdown interaction in the framework. Dropdowns are the most frequent and most
 * fragile UI element across platforms, so this class concentrates the robust open/type/wait/select logic in
 * one place. Call these statically; never instantiate.
 *
 * WHICH METHOD TO USE (read this before adding a new call):
 *
 *  LOGGING: every method logs the selection in one of two forms, and the methods that read the options print them
 *  first (at most 15, then "... +n more"):
 *    static:       "<name> dropdown options (<n>): [...]"               "<name> selected: <value>"
 *    searchable:   "<name> search dropdown options (<n>): [...]"        "<name> search selected: <value>"
 *    multi-select: "<name> multi-select dropdown options (<n>): [...]"  "<name> multi-select selected: [<values>]"
 *
 *  SELECTING A VALUE (the three methods below take a By or a WebElement / @FindBy field)
 *   - selectStaticOption(By|input, name, value, listedOptions)
 *       STATIC dropdown (fixed list, shown in full when opened). Clicks it open, clears the shown text (never
 *       types), prints the options, checks every listed option is shown, clicks the value, checks the field took
 *       it. Works on create and edit forms. The tenant keeps the lists as constants; TestData.resolveDropdowns(map)
 *       turns a JSON null into a random listed option. Stops at the first problem.
 *   - selectSearchableOption(By|input, name, value)
 *       SEARCHABLE dropdown (options come from a search). Types the full value char by char, prints the results,
 *       checks every result contains the value, clicks the exact value, checks the field took it. Null/empty fails.
 *   - selectMultiOptions(By control, By chips | control, chipList, name, values, listedOptions)
 *       STATIC MULTI-SELECT (no input to type into, the panel stays open, picked values show as chips). Clicks the
 *       control open, prints the options, checks every listed option is shown, clicks each value by its exact text,
 *       closes the panel with ESCAPE, checks the chips show exactly the values. Stops at the first problem.
 *   - selectFromSearchableSelectVerified(By, name, value)
 *       Custom React searchable-select (div wrapper + inner input with a "Select ..." placeholder, floating
 *       `.searchable-menu` portal). Types to filter, waits for async options, confirms the value is actually
 *       OFFERED, clicks it, and VERIFIES the field committed. Throws on not-offered / not-committed. This is
 *       the preferred searchable path for lookups such as a customer, a product or a city.
 *   - selectFromSearchableSelect(input, name, value)
 *       Same custom searchable-select but WITHOUT the strict commit verification. Use only where the input
 *       pre-fills a value that must be cleared first (e.g. a location selector) and strict verification is
 *       not required.
 *   - selectFromSearchableDropdownUniversal(input, name, value[, charWise])
 *       Broad searchable handler for MUI/react-select/tag-input/listbox style menus (the most common kind).
 *       Supports keyboard-nav fallback. Use for those platforms' searchable widgets.
 *   - selectFromNonSearchableDropdown(By|input, name, value)
 *       Non-searchable dropdowns: native <select>, aria-labelledby button menus, listboxes, Bootstrap menus.
 *       Opens and clicks the option by visible text. Use when there is no search box to type into.
 *   - selectFromNormalDropdown(By|input, name, value)
 *       Native <select> OR a custom non-searchable trigger; also falls through to the searchable-select
 *       matcher if the trigger opens a portal menu. A pragmatic "just select this value" for simple menus.
 *   - selectFromDropdown / selectFromDropdownByAreaLabel / selectFromDropdownWithSelectTag /
 *     selectFromSearchableDropdown / selectFromSearchableDropdownUsingClick
 *       Older/specific variants kept for backward compatibility with existing pages. Prefer the
 *       methods above for new code.
 *
 *  READING / INSPECTING (no selection)
 *   - getAllNonSearchableDropdownOptions(By|element, name)
 *       Opens a non-searchable dropdown and returns its visible option strings. Use to drive data-light
 *       behaviour (e.g. pick a value), to assert available options, or to fail when a dropdown is unexpectedly
 *       empty.
 *   - getAllSearchableDropdownOptions(By, name, typedFilter)
 *       Types `typedFilter` into a searchable-select and returns the rendered option strings (empty filter =
 *       whatever shows on open). A READ, selects nothing. Use to inspect what the backend offered.
 *   - isValuePresentInSearchableDropdown(By, name, value)
 *       Convenience boolean over the reader: is `value` actually offered? Use to confirm a value is selectable
 *       BEFORE committing to it (e.g. a DB-discovered record that might be inactive or out of a form's scope).
 *
 *  RANDOM (data-light)
 *   - selectRandomOptionFromNonSearchableDropdown(By, name)
 *       Picks and selects a random option from a NON-searchable dropdown. Use ONLY for a mandatory dropdown
 *       whose value is irrelevant to assertions/handoff and is not supplied via JSON — it removes throwaway
 *       data. The chosen value is logged so the run stays reproducible. NEVER use for searchable dropdowns or
 *       any field feeding a later assertion/chain (non-deterministic).
 *   - selectRandomOptionFromSearchableDropdown(By, name)
 *       Same as above but for a SEARCHABLE-select (reads options then picks + verifies). Same guardrail: only
 *       for a mandatory, assertion-irrelevant, non-handoff field not supplied via JSON.
 */
public class DropdownActions {

    private DropdownActions() {    }

    //method to select data form the searchable dropdown - 1. enter data to dropdown, 2. selects using down arrow and enter key, 3. wait until the dropdown is closed
    public static void selectFromSearchableDropdown(WebElement element, String dropdownName, String value) {

        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        InputActions.clearInputField(input);

        Actions actions = new Actions(DriverManager.getDriver());

        try {

            InputActions.enterData(input, value);
            ElementActions.clickElement(input);

            WaitFactory.waitForCondition(driver ->
                    "true".equals(input.getAttribute("aria-expanded"))
            );

            actions.sendKeys(Keys.ARROW_DOWN).sendKeys(Keys.ENTER).perform();

            WaitFactory.waitForCondition(driver ->
                    "false".equals(input.getAttribute("aria-expanded"))
            );

            LoggerUtils.info(dropdownName + " search selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select from searchable dropdown : " + value, e);
        }

    }

    //method to select value from the dropdown
    public static void selectFromDropdown(WebElement element, String dropdownName, String value) {

        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        ElementActions.clickElement(input);

        try {
            //Step 1: Extract clean parent XPath from WebElement
            String inputStr = input.toString();
            String parentXpath = inputStr.substring(
                    inputStr.indexOf("-> xpath: ") + 10,
                    inputStr.length() - 1
            );
            //Step 2: Get child XPath from By
            By valBy = LocatorBuilder.getDynamicXPath("*", "text()", value, false);
            String childXpath = valBy.toString().replace("By.xpath: ", "");
            //Step 3: Combine both
            String finalXpath = parentXpath + childXpath;
            //Step 4: Find and click
            WebElement val = DriverManager.getDriver().findElement(By.xpath(finalXpath));

            WaitFactory.waitFor(val, WaitType.CLICKABLE);
            ElementActions.clickElement(val);

            LoggerUtils.info(dropdownName + " selected: " + value);
        } catch (Exception e) {
            LoggerUtils.error("Unable to select from dropdown : " + value, e);
        }

    }

    public static void selectFromDropdownByAreaLabel(WebElement dropdownBtn, String dropdownName, String value) {

        // Step 1: Click dropdown button
        WebElement button = WaitFactory.waitFor(dropdownBtn, WaitType.CLICKABLE);
        ElementActions.clickElement(button);

        try {
            // Step 2: Get button ID
            String buttonId = button.getAttribute("id");

            // Step 3: Build xpath using aria-labelledby
            String optionXpath = "//div[@aria-labelledby='" + buttonId + "']//span[text()='" + value + "']";

            // Step 4: Find and click option
            WebElement option = WaitFactory.waitFor(
                    By.xpath(optionXpath),
                    WaitType.CLICKABLE
            );

            ElementActions.clickElement(option);

            LoggerUtils.info(dropdownName + " selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select from dropdown: " + value, e);
        }
    }

    //method to select value from the dropdown (By)
    public static void selectFromDropdown(By element, String dropdownName, String value) {

        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        ElementActions.clickElement(input);

        try {
            WebElement val = DriverManager.getDriver().findElement(LocatorBuilder.getByVisibleText(value));
            WaitFactory.waitFor(val, WaitType.CLICKABLE);

            ElementActions.clickElement(val);

            LoggerUtils.info(dropdownName + " selected: " + value);
        } catch (Exception e) {
            LoggerUtils.error("Unable to select from dropdown : " + value, e);
        }

    }

    /**
     * Selects an option from a normal (non-searchable) dropdown.
     * Handles both native HTML <select> tags and custom clickable triggers.
     *
     * @param element Locator of the dropdown element
     * @param dropdownName Name of the dropdown for logging
     * @param value Text of the option to select
     */
    public static void selectFromNormalDropdown(By element, String dropdownName, String value) {
        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        selectFromNormalDropdown(input, dropdownName, value);
    }

    public static void selectFromNormalDropdown(WebElement element, String dropdownName, String value) {
        try {
            // 1. Native HTML <select> tag check
            if ("select".equalsIgnoreCase(element.getTagName())) {
                Select select = new Select(element);
                select.selectByVisibleText(value);
                LoggerUtils.info(dropdownName + " selected: " + value);
                return;
            }

            // 2. Custom non-searchable dropdown: click trigger to open
            ElementActions.clickElement(element);
            Thread.sleep(300);

            // 3. If it opened a searchable-menu or custom portal dropdown, try selectSearchableSelectDropdown
            if (selectSearchableSelectDropdown(value)) {
                LoggerUtils.info(dropdownName + " selected: " + value);
                return;
            }

            // 4. Find and click option by visible text in opened menu/options
            By optionLocator = By.xpath(
                    "//div[contains(@class,'dropdown-menu') or contains(@class,'show') or @role='listbox']//*[normalize-space()='" + value + "'] | " +
                    "//div[@role='listbox']//div[contains(.,'" + value + "')] | " +
                    "//button[contains(@class,'dropdown-item') and normalize-space()='" + value + "'] | " +
                    "//li[contains(@role,'option') and normalize-space()='" + value + "'] | " +
                    "//*[contains(@class,'dropdown') or contains(@class,'select')]//*[normalize-space()='" + value + "'] | " +
                    "//*[normalize-space()='" + value + "']"
            );

            WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
            ElementActions.clickElement(option);
            LoggerUtils.info(dropdownName + " selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select from normal dropdown: " + value, e);
        }
    }

    public static void selectFromSearchableDropdownUsingClick(WebElement element, String dropdownName, String value) {

        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        InputActions.clearInputField(input);

        try {

            InputActions.enterData(input, value);
            ElementActions.clickElement(input);

            WaitFactory.waitForCondition(driver ->
                    "true".equals(input.getAttribute("aria-expanded"))
            );

            WaitFactory.waitFor(By.xpath("//ul[@role='listbox']//*[text()='" + (value) + "']"), WaitType.CLICKABLE);

            ElementActions.clickElement(By.xpath("//ul[@role='listbox']//*[text()='" + (value) + "']"));

            WaitFactory.waitForCondition(driver ->
                    "false".equals(input.getAttribute("aria-expanded"))
            );

            LoggerUtils.info(dropdownName + " search selected: " + value);

        } catch (Exception e) {

            LoggerUtils.error("Unable to select from searchable dropdown : " + value, e);

        }

    }

    public static void selectFromDropdownWithSelectTag(WebElement element, String dropdownName, String value) {

        WaitFactory.waitFor(element, WaitType.CLICKABLE);
        Select select = new Select(element);

        try {
            select.selectByVisibleText(value);
            LoggerUtils.info(dropdownName + " selected: " + value);
        } catch (Exception e) {
            LoggerUtils.error("Unable to select from normal dropdown : " + value, e);
        }

    }

    public static void selectFromSearchableDropdownUniversal(WebElement inputField, String dropdownName, String value, boolean enterDataCharWise) {

        WebElement input = WaitFactory.waitFor(inputField, WaitType.CLICKABLE);
        Actions actions = new Actions(DriverManager.getDriver());

        try {

            // Clear existing selection using cross icon if present
            try {
                List<WebElement> clearCross = input.findElements(By.xpath(
                        "./ancestor::div[contains(@class,'input-wrapper')]//span[contains(@class,'searchable-select-cross')] | " +
                        "./ancestor::div[contains(@class,'searchable-select')]//span[contains(@class,'searchable-select-cross')]"
                ));
                if (!clearCross.isEmpty() && clearCross.get(0).isDisplayed()) {
                    ElementActions.clickElement(clearCross.get(0));
                    Thread.sleep(100);
                }
            } catch (Exception ignored) {
            }

            InputActions.clearInputField(input);

            ElementActions.clickElement(input);

            Thread.sleep(100);

            if (enterDataCharWise) {
                InputActions.enterDataCharWise(input, value);
            } else {
                InputActions.enterData(input, value);
            }

            selectDropdown(input, actions, value);

            LoggerUtils.info(dropdownName + " search selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select dropdown: " + value, e);
        }
    }

    public static void selectFromSearchableDropdownUniversal(WebElement inputField, String dropdownName, String value) {
        selectFromSearchableDropdownUniversal(inputField, dropdownName, value, false);
    }

    public static void selectFromSearchableSelect(By inputLocator, String dropdownName, String value) {
        WebElement input = WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE);
        selectFromSearchableSelect(input, dropdownName, value);
    }

    /**
     * Verified searchable-select for custom React {@code *_select} components (div wrapper + input whose
     * placeholder is "Select ..."). Opens, types to filter, clicks the matching option, then CONFIRMS the
     * value actually committed by reading the input's value attribute. Retries the full cycle up to 3 times
     * and throws if the selection never commits — eliminating the silent false-positive where the log says
     * "selected" but the field stays empty.
     *
     * @param inputLocator locator of the inner search input (e.g. orderForm__customer_input)
     * @param dropdownName label for logging
     * @param value        option text to select
     */
    public static void selectFromSearchableSelectVerified(By inputLocator, String dropdownName, String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Dropdown '" + dropdownName + "' received null/empty value. "
                    + "Tester must supply a valid option (zero defensive guards in actions).");
        }
        String expected = value.trim();
        int maxAttempts = 3;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                WebElement input = WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE);

                // open + type (enterData safely clears any existing text before typing)
                ElementActions.clickElement(input);
                InputActions.enterData(input, expected);

                // Presence gate: the typed value MUST actually appear as a selectable option. If the menu
                // rendered no matching option — whether it is empty ("Data not found") or shows only
                // non-matching entries — the value is genuinely not offered (e.g. an inactive or out-of-scope
                // record). Fail fast and loud; do NOT fall through to a commit check that could be
                // fooled by the text still sitting in the search input.
                List<WebElement> rendered = waitForMatchingSearchableOptions(expected, 8000);
                boolean offered = findMatchingOption(rendered, expected) != null;
                if (!offered) {
                    throw new IllegalStateException("Value '" + expected + "' is not offered in dropdown '"
                            + dropdownName + "' (" + (rendered.isEmpty() ? "no options rendered / 'Data not found'"
                            : "options rendered but none match") + "). It is likely inactive or outside this "
                            + "form's scope. Ensure the linked record is active, or pin a valid value in JSON.");
                }

                // Click the matching option (reuses the robust async-aware option matcher).
                boolean clicked = selectSearchableSelectDropdown(expected);

                try { Thread.sleep(300); } catch (InterruptedException ignored) {}

                if (clicked && isSelectCommitted(inputLocator, expected)) {
                    LoggerUtils.info(dropdownName + " search selected: " + expected);
                    return;
                }

                LoggerUtils.warn(dropdownName + " selection not committed (attempt " + attempt + "/" + maxAttempts
                        + "). clickedOption=" + clicked + ". Retrying.");

            } catch (IllegalStateException notOffered) {
                throw notOffered;
            } catch (Exception e) {
                LoggerUtils.warn(dropdownName + " select attempt " + attempt + "/" + maxAttempts + " errored: " + e.getMessage());
            }
        }

        throw new IllegalStateException("Failed to select '" + expected + "' in dropdown '" + dropdownName
                + "' after " + maxAttempts + " attempts — value never committed (field still shows placeholder). "
                + "Locator: " + inputLocator);
    }

    // Debounce-aware presence wait: after typing a value, the menu can first show a STALE unfiltered list (e.g. the
    // default first page of records) that stays stable longer than the 250ms stability window, and only after the
    // input's debounce (~1s) + API round-trip does the filtered result render. Keep polling until an option
    // matching {@code expected} renders, up to {@code timeoutMs}; return the last snapshot otherwise (caller decides).
    private static List<WebElement> waitForMatchingSearchableOptions(String expected, long timeoutMs) {
        List<WebElement> first = waitForSearchableOptions();
        // Strict (exact / substring) match only: the loose token fallback of findMatchingOption would accept a
        // STALE list (e.g. token "city" of "Old City" matching "City Centre") and stop waiting too early.
        if (hasStrictMatch(first, expected)) {
            return first;
        }
        try {
            return FluentWaitConfig.getWait(Math.max(1, timeoutMs / 1000), 250).until(driver -> {
                List<WebElement> now = collectValidOptions(driver.findElements(SEARCHABLE_OPTIONS_BY));
                return hasStrictMatch(now, expected) ? now : null;
            });
        } catch (TimeoutException timeout) {
            return collectValidOptions(DriverManager.getDriver().findElements(SEARCHABLE_OPTIONS_BY));
        }
    }

    private static boolean hasStrictMatch(List<WebElement> options, String value) {
        String want = value.trim().toLowerCase();
        for (WebElement opt : options) {
            try {
                String text = opt.getText().trim().toLowerCase();
                if (!text.isEmpty() && (text.equals(want) || text.contains(want))) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    // Waits (resiliently) for the searchable option set to render after typing, then returns the valid
    // (displayed, non-utility) option elements. Shared by the verified-select presence gate and the readers.
    private static List<WebElement> waitForSearchableOptions() {
        By loaderBy = By.xpath("//div[contains(@class,'loader') or contains(@class,'spinner')]");
        long deadline = System.currentTimeMillis() + 15000;
        String prevSignature = null;
        while (System.currentTimeMillis() < deadline) {
            boolean isLoading = DriverManager.getDriver().findElements(loaderBy).stream()
                    .anyMatch(DropdownActions::isDisplayedSafe);
            List<WebElement> valid = collectValidOptions(DriverManager.getDriver().findElements(SEARCHABLE_OPTIONS_BY));
            String signature = optionSignature(valid);
            if (!isLoading && !valid.isEmpty() && signature.equals(prevSignature)) {
                return valid;
            }
            prevSignature = signature;
            try { Thread.sleep(250); } catch (InterruptedException ignored) { break; }
        }
        return collectValidOptions(DriverManager.getDriver().findElements(SEARCHABLE_OPTIONS_BY));
    }

    /**
     * Returns true only if the select has genuinely committed to the expected value. Reads the committed text
     * via {@link ElementStateQueries#getText} (which falls back to the value attribute and a nested input, so
     * it works across the custom select wrappers). Accepts an exact case-insensitive match, OR the committed
     * text CONTAINING the expected value (handles ID-prefixed option labels such as "12-Northgate" for an
     * expected "Northgate"). It deliberately does NOT accept the reverse (expected containing a shorter
     * committed string), because that is the placeholder/partial false-positive that made empty fields look
     * selected.
     */
    private static boolean isSelectCommitted(By inputLocator, String expected) {
        return isSelectCommitted(() -> DriverManager.getDriver().findElement(inputLocator), expected);
    }

    private static boolean isSelectCommitted(Supplier<WebElement> field, String expected) {
        try {
            String committed = ElementStateQueries.getText(field.get());
            if (committed == null || committed.trim().isEmpty()) {
                return false;
            }
            String actual = committed.trim().toLowerCase();
            String want = expected.trim().toLowerCase();
            return actual.equals(want) || actual.contains(want);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Dedicated selection method for custom Searchable Select dropdowns (e.g. a location selector:
     * div.dropdown.searchable-select).
     * Clears any existing pre-selected value via cross icon, enters search text, and clicks matching option.
     */
    public static void selectFromSearchableSelect(WebElement inputField, String dropdownName, String value) {
        WebElement input = WaitFactory.waitFor(inputField, WaitType.CLICKABLE);
        WebDriver driver = DriverManager.getDriver();

        try {
            // 1. Clear pre-selected value via THIS input's own cross icon if present. Scoped strictly to the
            //    input's own wrapper/searchable-select ancestor — never a global match, which would otherwise
            //    click a SIBLING dropdown's cross (e.g. clearing an already-selected Store while selecting the
            //    TO dropdown on the same modal).
            try {
                List<WebElement> clearCross = input.findElements(By.xpath(
                        "./ancestor::div[contains(@class,'input-wrapper')]//span[contains(@class,'searchable-select-cross')] | " +
                        "./ancestor::div[contains(@class,'searchable-select')]//span[contains(@class,'searchable-select-cross')]"
                ));
                if (!clearCross.isEmpty() && clearCross.get(0).isDisplayed()) {
                    ElementActions.clickElement(clearCross.get(0));
                    Thread.sleep(200);
                }
            } catch (Exception ignored) {
            }

            // 2. Click input and clear text
            ElementActions.clickElement(input);
            InputActions.clearInputField(input);
            Thread.sleep(100);

            // 3. Type value
            InputActions.enterData(input, value);

            // 4. Select from dropdown menu
            boolean selected = selectSearchableSelectDropdown(value);

            if (!selected) {
                // No option matched the value or one of its words: fail instead of picking whatever option comes first
                throw new IllegalStateException("No option matching '" + value + "' in searchable select " + dropdownName);
            }

            // Wait for the menu to close (it animates out) instead of a fixed sleep
            try {
                FluentWaitConfig.getWait(2).until(ExpectedConditions.invisibilityOfElementLocated(By.cssSelector("div.searchable-menu.show")));
            } catch (TimeoutException ignored) {
                // the menu stays open on some screens; the selection is already done
            }

            LoggerUtils.info(dropdownName + " search selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select from searchable select: " + value, e);
        }
    }

    private static void selectDropdown(WebElement input, Actions actions, String value) {

        WaitFactory.waitForCondition(driver -> {

            String ariaExpanded = input.getAttribute("aria-expanded");

            if ("true".equals(ariaExpanded)) {
                return true;
            }

            if (!driver.findElements(By.xpath("//div[contains(@class,'searchable-select-button') and @aria-expanded='true']")).isEmpty()) {
                return true;
            }

            if (!driver.findElements(By.xpath("//div[contains(@class,'react-select__menu') and contains(@class,'react-select__menu--is-open')]")).isEmpty()) {
                return true;
            }

            if (!driver.findElements(By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]")).isEmpty()) {
                return true;
            }

            if (!driver.findElements(By.xpath("//div[contains(@class,'listing-search-dropdown')]//a")).isEmpty()) {
                return true;
            }

            if (!driver.findElements(By.xpath("//div[contains(@class,'searchable-select')]//*[self::div or self::span or self::li or self::a][not(contains(@class,'searchable-select-button')) and not(contains(@class,'input-wrapper'))]")).isEmpty()) {
                return true;
            }

            return false;
        });

        WaitFactory.waitForCondition(driver -> {

            if (isSearchableSelectReady(driver)) {
                return true;
            }

            if (isReactTagInputReady(driver)) {
                return true;
            }

            if (isReactSelectReady(driver)) {
                return true;
            }

            if (isBootstrapDropdownReady(driver)) {
                return true;
            }

            if (isTableDropdownReady(driver)) {
                return true;
            }

            if (isListBoxReady(driver)) {
                return true;
            }

            if (isCustomListingReady(driver)) {
                return true;
            }

            if (isReactMultiSelectReady(driver)) {
                return true;
            }

            return false;
        });

        try {
            Thread.sleep(400);
        } catch (InterruptedException ignored) {
        }

        if (selectSearchableSelectDropdown(value)) {
            return;
        }

        if (selectReactMultiSelect(value)) {
            return;
        }

        if (selectReactSelectDropdown(value)) {
            return;
        }

        if (selectTableDropdown(value)) {
            return;
        }

        if (selectBootstrapDropdown(value)) {
            return;
        }

        if (selectCustomListingDropdown(value)) {
            return;
        }

        if (selectListBoxDropdown(value)) {
            return;
        }

        if (selectMuiKeyboardDropdown(input, actions)) {
            return;
        }

        selectGenericDropdown(value);
    }

    private static boolean isSearchableSelectReady(WebDriver driver) {
        return !driver.findElements(By.xpath(
                "//div[contains(@class,'searchable-select')]//div[contains(@class,'dropdown-menu') or contains(@class,'searchable-select-menu') or contains(@class,'show')] | " +
                "//div[contains(@class,'searchable-select-button') and @aria-expanded='true']"
        )).isEmpty();
    }

    private static boolean selectSearchableSelectDropdown(String value) {
        WebDriver driver = DriverManager.getDriver();

        // XPath for candidate option elements inside the floating searchable menu / dropdown portal.
        final By optionsBy = By.xpath(
                "//div[contains(@class,'searchable-menu')]//button[contains(@class,'dropdown-item')] | " +
                "//div[contains(@class,'searchable-menu')]//span[contains(@class,'searchable-select-item-label')] | " +
                "//div[contains(@class,'searchable-menu')]//div[contains(@class,'searchable-main-div')]//button | " +
                "//div[contains(@class,'dropdown-menu') or contains(@class,'show')]//button[contains(@class,'dropdown-item')] | " +
                "//div[contains(@class,'dropdown-menu') or contains(@class,'show')]//span[contains(@class,'searchable-select-item-label')]"
        );
        final By loaderBy = By.xpath("//div[contains(@class,'loader') or contains(@class,'spinner')]");

        try {
            // Resilient wait window for slow APIs/networks. Poll until: loader gone AND a MATCHING option is
            // present AND the option set is STABLE across two consecutive polls (so an in-flight API re-render
            // does not rug-pull the element between find and click). 15s absorbs sustained slow responses.
            long deadline = System.currentTimeMillis() + 15000;
            String prevSignature = null;

            while (System.currentTimeMillis() < deadline) {
                boolean isLoading = driver.findElements(loaderBy).stream().anyMatch(DropdownActions::isDisplayedSafe);

                List<WebElement> validOptions = collectValidOptions(driver.findElements(optionsBy));
                String signature = optionSignature(validOptions);
                boolean hasMatch = findMatchingOption(validOptions, value) != null;

                // Require: not loading, a match exists, and the menu is stable (same signature as last poll).
                if (!isLoading && hasMatch && signature.equals(prevSignature)) {
                    break;
                }
                prevSignature = signature;
                Thread.sleep(250);
            }

            // Click with a fresh re-lookup + stale retry: the option is re-found immediately before each click
            // so a menu re-render (new API batch) between find and click cannot cause a lost/stale click.
            for (int clickAttempt = 1; clickAttempt <= 3; clickAttempt++) {
                List<WebElement> validOptions = collectValidOptions(driver.findElements(optionsBy));
                WebElement match = findMatchingOption(validOptions, value);
                if (match == null) {
                    LoggerUtils.warn("Searchable option '" + value + "' not found on click attempt " + clickAttempt
                            + " (rendered: " + optionSignature(validOptions) + ")");
                    return false; // caller retries the whole open/type/click cycle
                }
                try {
                    ElementActions.clickElement(match);
                    // Confirm the selection committed at the UI layer: the CLICKED option is no longer rendered.
                    // (Not "no menu open at all": a cascading form may auto-open the NEXT select's menu, e.g.
                    // Colour after Pattern, which made a successful click look like a failure.)
                    Thread.sleep(200);
                    if (findMatchingOption(collectValidOptions(driver.findElements(optionsBy)), value) == null) {
                        return true;
                    }
                    // Our option is still rendered: the list may have re-rendered; retry with a fresh lookup.
                } catch (StaleElementReferenceException stale) {
                    // Re-render between find and click: loop re-finds and retries.
                } catch (Exception e) {
                    LoggerUtils.warn("Searchable option '" + value + "' click errored: " + e.getMessage());
                    return false;
                }
                Thread.sleep(200);
            }
            return false;

        } catch (Exception e) {
            return false;
        }
    }

    // Filters raw candidates to displayed, non-empty, non-utility (cross/loader/spinner) option elements.
    private static List<WebElement> collectValidOptions(List<WebElement> raw) {
        List<WebElement> valid = new ArrayList<>();
        for (WebElement o : raw) {
            try {
                if (!o.isDisplayed()) continue;
                String t = o.getText().trim();
                if (t.isEmpty()) continue;
                String cls = o.getAttribute("class");
                if (cls != null && (cls.contains("cross") || cls.contains("loader") || cls.contains("spinner"))) continue;
                valid.add(o);
            } catch (Exception ignored) {}
        }
        return valid;
    }

    // Resolves the best matching option for the value: exact (case-insensitive) → substring → token.
    private static WebElement findMatchingOption(List<WebElement> options, String value) {
        String wanted = value.trim();
        String wantedLower = wanted.toLowerCase();

        // 1. The option text is the requested value (ignoring case)
        for (WebElement opt : options) {
            try { if (opt.getText().trim().equalsIgnoreCase(wanted)) return opt; } catch (Exception ignored) {}
        }

        // 2. The option text contains the requested value (an id or prefix in front, for example "12-Riverside Depot").
        // Only one option may qualify: with two or more the choice would be a guess, so none is clicked.
        WebElement containing = uniqueOption(options, text -> text.contains(wantedLower), "contains", wanted);
        if (containing != null) return containing;

        // 3. The requested value contains the option text (a suffix in the data, for example "Riverside (HQ)"). Same uniqueness rule.
        // A different word that merely shares a token with the request ("Riverside Park" for "Riverside") is never accepted.
        return uniqueOption(options, text -> !text.isEmpty() && wantedLower.contains(text), "is contained in", wanted);
    }

    // The single option whose lower-case text satisfies the test; null when none or more than one does (the ambiguity is logged)
    private static WebElement uniqueOption(List<WebElement> options, Predicate<String> test, String relation, String wanted) {
        List<WebElement> hits = new ArrayList<>();
        for (WebElement opt : options) {
            try {
                if (test.test(opt.getText().trim().toLowerCase())) hits.add(opt);
            } catch (Exception ignored) {}
        }
        if (hits.size() == 1) {
            try {
                LoggerUtils.warn("Dropdown: no option equals '" + wanted + "'; using '" + hits.get(0).getText().trim() + "' (option text " + relation + " the value).");
            } catch (Exception ignored) {}
            return hits.get(0);
        }
        if (hits.size() > 1) {
            LoggerUtils.warn("Dropdown: " + hits.size() + " options match '" + wanted + "' (" + relation + "), none is chosen: " + optionSignature(hits));
        }
        return null;
    }

    // Stable signature of the current option set (count + concatenated texts) to detect re-renders between polls.
    private static String optionSignature(List<WebElement> options) {
        StringBuilder sb = new StringBuilder().append(options.size()).append('|');
        for (WebElement o : options) {
            try { sb.append(o.getText().trim()).append(';'); } catch (Exception e) { sb.append("?;"); }
        }
        return sb.toString();
    }

    private static boolean isDisplayedSafe(WebElement el) {
        try { return el.isDisplayed(); } catch (Exception e) { return false; }
    }

    private static boolean isReactTagInputReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//div[contains(@class,'react-tag-input__menu')]")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//div[contains(@class,'react-tag-input__option') and not(@aria-disabled='true')]")).size() > 0;
    }

    private static boolean isReactSelectReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//div[contains(@class,'react-select__menu')]")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//div[contains(@class,'react-select__option')]")).size() > 0;
    }

    private static boolean isBootstrapDropdownReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//a")).size() > 0;
    }

    private static boolean isTableDropdownReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//tr[contains(@class,'mui-product-option')]")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//tr[contains(@class,'mui-product-option') and not(@aria-disabled='true')]")).size() > 0;
    }

    private static boolean isListBoxReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//ul[@role='listbox']")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//ul[@role='listbox']//*[@role='option' and not(@aria-disabled='true')]")).size() > 0;
    }

    private static boolean isCustomListingReady(WebDriver driver) {

        if (driver.findElements(By.xpath("//div[contains(@class,'listing-search-dropdown')]//a[contains(@class,'dropdown-item')]")).isEmpty()) {
            return false;
        }

        return driver.findElements(By.xpath("//div[contains(@class,'listing-search-dropdown')]//a[contains(@class,'dropdown-item')]")).size() > 0;
    }

    private static boolean isReactMultiSelectReady(WebDriver driver) {

        return !driver.findElements(
                By.xpath("//input[contains(@id,'react-select') and @role='combobox']")
        ).isEmpty();
    }

    private static boolean selectReactSelectDropdown(String value) {

        if (DriverManager.getDriver().findElements(By.xpath("//div[contains(@class,'react-select__menu')]")).isEmpty()) {
            return false;
        }

        By exactLocator = By.xpath("//div[contains(@class,'react-select__option') and normalize-space()='" + value + "']");

        List<WebElement> exactMatches = DriverManager.getDriver().findElements(exactLocator);

        if (!exactMatches.isEmpty()) {

            WebElement option = WaitFactory.waitFor(exactLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(option);

        } else {

            By partialLocator = By.xpath("//div[contains(@class,'react-select__option') and contains(normalize-space(),'" + value + "')]");

            WebElement option = WaitFactory.waitFor(partialLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(option);
        }

        return true;
    }

    private static boolean selectTableDropdown(String value) {

        if (DriverManager.getDriver().findElements(By.xpath("//tr[contains(@class,'mui-product-option')]")).isEmpty()) {
            return false;
        }

        By matchLocator = By.xpath("//tr[contains(@class,'mui-product-option') and not(@aria-disabled='true')]" + "[.//*[contains(normalize-space(),'" + value + "') or contains(@title,'" + value + "')]]");

        List<WebElement> matches = DriverManager.getDriver().findElements(matchLocator);

        if (!matches.isEmpty()) {

            WebElement option = WaitFactory.waitFor(matchLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(option);

        } else {

            By firstRowLocator = By.xpath("(//tr[contains(@class,'mui-product-option') and not(@aria-disabled='true')])[1]");

            List<WebElement> options = WaitFactory.waitForElements(firstRowLocator);

            if (!options.isEmpty()) {
                ElementActions.clickElement(options.get(0));
            }
        }

        return true;
    }

    private static boolean selectBootstrapDropdown(String value) {

        if (DriverManager.getDriver().findElements(By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//a")).isEmpty()) {
            return false;
        }

        try {

            By optionLocator = By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//a[normalize-space()='" + value + "']");

            WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);

            option.sendKeys(Keys.ENTER);

            return true;

        } catch (Exception ignored) {

        }

        try {

            By optionLocator = By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//a[.//*[contains(normalize-space(),'" + value + "')]]");

            WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);

            option.sendKeys(Keys.ENTER);

            return true;

        } catch (Exception ignored) {

        }

        return true;
    }

    private static boolean selectCustomListingDropdown(String value) {

        if (DriverManager.getDriver().findElements(By.xpath("//div[contains(@class,'listing-search-dropdown')]//a[contains(@class,'dropdown-item')]")).isEmpty()) {
            return false;
        }

        try {

            By optionLocator = By.xpath("//div[contains(@class,'listing-search-dropdown')]//a[contains(@class,'dropdown-item')][contains(.,'" + value + "')]");

            List<WebElement> options = DriverManager.getDriver().findElements(optionLocator);

            if (options.isEmpty()) {

                optionLocator = By.xpath("(//div[contains(@class,'listing-search-dropdown')]//a[contains(@class,'dropdown-item')])[1]");

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);

                ElementActions.clickElement(option);

            } else {

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);

                ElementActions.clickElement(option);
            }

            return true;

        } catch (Exception e) {

            LoggerUtils.error("Unable to select custom listing dropdown : " + value,e);

            return true;
        }
    }

    private static boolean selectListBoxDropdown(String value) {

        if (DriverManager.getDriver().findElements(By.xpath("//ul[@role='listbox']")).isEmpty()) {
            return false;
        }

        By exactLocator = By.xpath("//ul[@role='listbox']//*[@role='option' and not(@aria-disabled='true') and normalize-space()='" + value + "']");

        List<WebElement> exactMatches = DriverManager.getDriver().findElements(exactLocator);

        if (!exactMatches.isEmpty()) {

            WebElement option = WaitFactory.waitFor(exactLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(option);

        } else {

            By partialLocator = By.xpath("//ul[@role='listbox']//*[@role='option' and not(@aria-disabled='true') and contains(normalize-space(),'" + value + "')]");

            WebElement option = WaitFactory.waitFor(partialLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(option);
        }

        return true;
    }

    private static boolean selectMuiKeyboardDropdown(WebElement input,Actions actions) {

        if (input.getAttribute("aria-controls") == null || input.getAttribute("aria-controls").isEmpty()) {
            return false;
        }

        String activeDescendant = input.getAttribute("aria-activedescendant");

        List<WebElement> options = DriverManager.getDriver().findElements(By.xpath("//*[@role='option' and not(@aria-disabled='true')]"));

        if (options.size() == 1 || (activeDescendant != null && !activeDescendant.isEmpty())) {

            actions.sendKeys(Keys.ENTER).perform();

        } else {

            actions.sendKeys(Keys.ARROW_DOWN)
                    .sendKeys(Keys.ENTER)
                    .perform();
        }

        return true;
    }

    private static boolean selectReactMultiSelect(String value) {

        try {

            By optionLocator = By.xpath(
                    "//div[contains(@id,'react-select') and @role='option']" +
                            "[normalize-space()='" + value + "']"
            );

            List<WebElement> options =
                    DriverManager.getDriver().findElements(optionLocator);

            if (!options.isEmpty()) {

                ElementActions.clickElement(options.get(0));

                return true;
            }

        } catch (Exception ignored) {
        }

        return false;
    }

    private static void selectGenericDropdown(String value) {

        By optionLocator = By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//*[contains(normalize-space(),'" + value + "')]");

        WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);

        ElementActions.clickElement(option);
    }

    public static void selectFromNonSearchableDropdown(WebElement element, String dropdownName, String value) {

        try {

            WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
            ElementActions.clickElement(input);

            // ===== SELECT TAG =====
            if (input.getTagName().equalsIgnoreCase("select")) {

                Select select = new Select(input);
                select.selectByVisibleText(value);
            }

            // ===== LISTBOX / AUTOCOMPLETE =====
            else if (!DriverManager.getDriver()
                    .findElements(By.xpath("//ul[@role='listbox']//li[@role='option']"))
                    .isEmpty()) {

                By optionLocator = By.xpath(
                        "//ul[@role='listbox']//li[@role='option' and normalize-space()='" + value + "']"
                );

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(option);
            }

            // ===== aria-labelledby dropdown =====
            // ===== aria-labelledby dropdown =====
            else if (input.getAttribute("id") != null &&
                    !input.getAttribute("id").trim().isEmpty()) {

                String buttonId = input.getAttribute("id");

                By optionLocator = By.xpath(
                        "//*[@aria-labelledby='" + buttonId + "']//*[normalize-space()='" + value + "']"
                );

                List<WebElement> options = DriverManager.getDriver().findElements(optionLocator);

                // Existing behaviour
                if (!options.isEmpty()) {
                    ElementActions.clickElement(options.get(0));
                }

                // Fallback for Bootstrap searchable dropdown
                else {

                    By fallbackLocator = By.xpath(
                            "//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//a[.//span[normalize-space()='" + value + "']]"
                    );

                    WebElement option = WaitFactory.waitFor(fallbackLocator, WaitType.CLICKABLE);
                    ElementActions.clickElement(option);
                }
            }

            // ===== NORMAL DROPDOWN =====
            else {

                By optionLocator = By.xpath(
                        "//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//*[normalize-space()='" + value + "']"
                );

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(option);
            }

            LoggerUtils.info(dropdownName + " selected: " + value);

        } catch (Exception e) {

            LoggerUtils.error("Unable to select from dropdown: " + value, e);
            throw e;
        }
    }

    public static void selectFromNonSearchableDropdown(By element, String dropdownName, String value) {

        WebElement input = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        ElementActions.clickElement(input);

        try {
            // SELECT TAG
            if (input.getTagName().equalsIgnoreCase("select")) {

                Select select = new Select(input);
                select.selectByVisibleText(value);

            }
            // aria-labelledby dropdown (button based)
            else if (input.getAttribute("id") != null) {

                String buttonId = input.getAttribute("id");

                By optionLocator = By.xpath(
                        "//div[@aria-labelledby='" + buttonId + "']//span[normalize-space()='" + value + "']"
                );

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(option);
            }
            // LISTBOX
            else if (!DriverManager.getDriver().findElements(By.xpath("//ul[@role='listbox']")).isEmpty()) {

                By optionLocator = By.xpath(
                        "//ul[@role='listbox']//*[normalize-space()='" + value + "']"
                );

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(option);
            }
            // NORMAL DROPDOWN MENU
            else {

                By optionLocator = By.xpath(
                        "//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//*[normalize-space()='" + value + "']"
                );

                WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(option);
            }

            LoggerUtils.info(dropdownName + " selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Unable to select from dropdown: " + value, e);
        }
    }

    // Temporary Method
    public static void selectGender(String value) {

        try {
            By inputLocator = By.id("use-autocomplete-demo-gender");
            WebElement input = WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE);

            ElementActions.clickElement(input);

            By listboxLocator = By.id("use-autocomplete-demo-gender-listbox");
            WaitFactory.waitFor(listboxLocator, WaitType.VISIBLE);

            By optionLocator = By.xpath(
                    "//ul[@id='use-autocomplete-demo-gender-listbox']//li//span[normalize-space()='" + value + "']"
            );

            WebElement option = WaitFactory.waitFor(optionLocator, WaitType.CLICKABLE);
            ElementActions.clickElement(option);

            LoggerUtils.info("Gender selected: " + value);

        } catch (Exception e) {
            LoggerUtils.error("Failed to select Gender: " + value, e);
            throw e;
        }
    }

    public static void selectProductSearchDropdown(String value) {

        try {

            By inputLocator = By.id("navbarFormList");

            WebElement input =
                    WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE);

            InputActions.clearInputField(input);

            ElementActions.clickElement(input);

            InputActions.enterData(input, value);

            // WAIT FOR OPTIONS
            By optionLocator = By.xpath(
                    "//div[contains(@class,'listing-search-dropdown')]//a[contains(.,'" + value + "')]"
            );

            WaitFactory.waitFor(optionLocator, WaitType.VISIBLE);

            List<WebElement> options =
                    DriverManager.getDriver().findElements(optionLocator);

            if (options.isEmpty()) {
                throw new RuntimeException("No dropdown options found");
            }

            // CLICK FIRST MATCH
            ElementActions.clickByJS(options.get(0));

            LoggerUtils.info("Product search selected: " + value);

        } catch (Exception e) {

            LoggerUtils.error("Unable to select dropdown value : " + value, e);

            throw e;
        }
    }

    // Created method to get all dropdown options from non-searchable dropdown
    public static List<String> getAllNonSearchableDropdownOptions(WebElement element, String dropdownName) {
        try {
            WebElement dropdown = WaitFactory.waitFor(element, WaitType.CLICKABLE);
            ElementActions.clickElement(dropdown);

            // Small wait so the menu/listbox has time to render
            WaitFactory.waitForCondition(driver -> {
                if ("select".equalsIgnoreCase(dropdown.getTagName())) {
                    return true; // native select already has options
                }

                String ariaExpanded = dropdown.getAttribute("aria-expanded");
                if ("true".equalsIgnoreCase(ariaExpanded)) {
                    return true;
                }

                List<WebElement> openedMenus = DriverManager.getDriver().findElements(
                        By.xpath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')] | " +
                                "//ul[@role='listbox'] | " +
                                "//*[@aria-expanded='true']")
                );

                return !openedMenus.isEmpty();
            });

            List<WebElement> optionElements = collectNonSearchableDropdownOptionElements(dropdown);
            LinkedHashSet<String> uniqueOptions = new LinkedHashSet<>();

            for (WebElement option : optionElements) {
                if (!isVisibleAndEnabled(option)) {
                    continue;
                }

                String text = extractDropdownText(option);
                if (text != null && !text.trim().isEmpty()) {
                    uniqueOptions.add(text.trim());
                }
            }

            List<String> options = new ArrayList<>(uniqueOptions);
            LoggerUtils.info(dropdownName + " dropdown options (" + options.size() + "): " + formatOptions(options));
            return options;

        } catch (Exception e) {
            LoggerUtils.error("Unable to fetch dropdown options : " + dropdownName, e);
            return Collections.emptyList();
        } finally {
            try {
                ElementActions.clickElement(element);
            } catch (Exception ignored) {
            }
        }
    }

    public static List<String> getAllNonSearchableDropdownOptions(By element, String dropdownName) {
        WebElement dropdown = WaitFactory.waitFor(element, WaitType.CLICKABLE);
        return getAllNonSearchableDropdownOptions(dropdown, dropdownName);
    }

    // Floating-menu option elements for a custom searchable select (same portal matcher the searchable
    // select-and-click uses), so the reader and the selector see the same option set.
    private static final By SEARCHABLE_OPTIONS_BY = By.xpath(
            "//div[contains(@class,'searchable-menu')]//button[contains(@class,'dropdown-item')] | " +
            "//div[contains(@class,'searchable-menu')]//span[contains(@class,'searchable-select-item-label')] | " +
            "//div[contains(@class,'searchable-menu')]//div[contains(@class,'searchable-main-div')]//button | " +
            "//div[contains(@class,'dropdown-menu') or contains(@class,'show')]//button[contains(@class,'dropdown-item')] | " +
            "//div[contains(@class,'dropdown-menu') or contains(@class,'show')]//span[contains(@class,'searchable-select-item-label')]"
    );

    /**
     * Opens a searchable-select, types {@code typedFilter} to trigger its async search, waits for the options
     * to render (reusing the resilient loader/stability wait), and returns the visible option strings. Does
     * NOT select anything — it is a read. Pass an empty/blank filter to list whatever the control shows on
     * open. Logs at debugger level; warns only when nothing rendered (the useful troubleshooting signal).
     *
     * @param inputLocator locator of the inner search input
     * @param dropdownName label for logging
     * @param typedFilter  text to type to filter (may be empty/blank to not filter)
     * @return rendered option strings (empty list if none)
     */
    public static List<String> getAllSearchableDropdownOptions(By inputLocator, String dropdownName, String typedFilter) {
        List<String> options = new ArrayList<>();
        try {
            WebElement input = WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE);
            ElementActions.clickElement(input);
            if (typedFilter != null && !typedFilter.isBlank()) {
                InputActions.enterData(input, typedFilter);
            }

            List<WebElement> rendered = (typedFilter != null && !typedFilter.isBlank())
                    ? waitForMatchingSearchableOptions(typedFilter, 5000)   // let the debounced search apply
                    : waitForSearchableOptions();
            for (WebElement opt : rendered) {
                try {
                    String t = opt.getText().trim();
                    if (!t.isEmpty() && !options.contains(t)) {
                        options.add(t);
                    }
                } catch (Exception ignored) {
                }
            }

            if (options.isEmpty()) {
                LoggerUtils.warn("No options rendered in searchable dropdown '" + dropdownName + "'"
                        + (typedFilter != null && !typedFilter.isBlank() ? " for filter '" + typedFilter + "'" : ""));
            } else {
                LoggerUtils.info(dropdownName + " search dropdown options (" + options.size() + "): " + formatOptions(options));
            }
        } catch (Exception e) {
            LoggerUtils.warn("Could not read searchable dropdown '" + dropdownName + "' options: " + e.getMessage());
        }
        return options;
    }

    /**
     * Returns true if {@code value} is actually offered as a selectable option in a searchable dropdown
     * (case-insensitive exact or substring match after typing the value). Use this to confirm a value can be
     * selected BEFORE committing to it — e.g. a discovered record that may be inactive or out of a form's
     * scope. Warns (not errors) when absent so the caller decides how to react.
     */
    public static boolean isValuePresentInSearchableDropdown(By inputLocator, String dropdownName, String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String want = value.trim().toLowerCase();
        List<String> options = getAllSearchableDropdownOptions(inputLocator, dropdownName, value.trim());
        for (String opt : options) {
            String o = opt.toLowerCase();
            if (o.equals(want) || o.contains(want) || want.contains(o)) {
                return true;
            }
        }
        LoggerUtils.warn("Value '" + value + "' is not present in searchable dropdown '" + dropdownName + "'");
        return false;
    }

    /**
     * Selects a random option from a NON-searchable dropdown. Intended only for mandatory dropdowns whose
     * value is irrelevant to downstream assertions/handoff and is not supplied via JSON — it removes the need
     * to author throwaway data. The chosen value is logged so a run is reproducible from the log. Never use
     * for searchable dropdowns or any field feeding a later assertion/chain. Throws when the dropdown renders
     * no options (a real precondition bug rather than something to silently skip).
     *
     * @return the option text that was selected
     */
    public static String selectRandomOptionFromNonSearchableDropdown(By element, String dropdownName) {
        List<String> options = getAllNonSearchableDropdownOptions(element, dropdownName);
        if (options.isEmpty()) {
            throw new IllegalStateException("No options available to pick randomly in dropdown '" + dropdownName + "'.");
        }
        String chosen = options.get(new Random().nextInt(options.size()));
        selectFromNormalDropdown(element, dropdownName, chosen);
        return chosen;
    }

    /**
     * Picks and selects a random option from a SEARCHABLE-select. Opens the control, reads the rendered
     * options (no filter), chooses one at random, selects it, and verifies the field committed. Same guardrail
     * as the non-searchable variant: use ONLY for a mandatory dropdown whose value is irrelevant to
     * assertions/handoff and is not supplied via JSON. The chosen value is logged so the run stays
     * reproducible. Throws when the control renders no options or the random pick fails to commit.
     *
     * @return the option text that was selected
     */
    public static String selectRandomOptionFromSearchableDropdown(By inputLocator, String dropdownName) {
        List<String> options = getAllSearchableDropdownOptions(inputLocator, dropdownName, "");
        if (options.isEmpty()) {
            throw new IllegalStateException("No options available to pick randomly in searchable dropdown '"
                    + dropdownName + "'.");
        }
        String chosen = options.get(new Random().nextInt(options.size()));
        selectFromSearchableSelectVerified(inputLocator, dropdownName, chosen);
        return chosen;
    }

    // ===== Static, searchable and multi-select selection =====
    // Each method takes a By or a WebElement (an @FindBy field), and every kind logs the same two lines:
    //   static:       "<name> dropdown options (<n>): [...]"               then "<name> selected: <value>"
    //   searchable:   "<name> search dropdown options (<n>): [...]"        then "<name> search selected: <value>"
    //   multi-select: "<name> multi-select dropdown options (<n>): [...]"  then "<name> multi-select selected: [<values>]"

    // At most this many options are printed in one line of the report and the terminal
    private static final int OPTIONS_PRINT_LIMIT = 15;

    /**
     * STATIC dropdown (a fixed list the screen shows in full when opened). Clicks it open, clears the text the field
     * shows (an edit form shows the current value, which would filter the list; nothing is typed), prints the options,
     * checks that every option in {@code listedOptions} is shown, then clicks the option whose text equals
     * {@code value} and checks the field shows it. Stops at the first problem: a listed option or the value not
     * shown, or the selection not taken.
     *
     * @param inputLocator  the field's input (clicking it opens the list)
     * @param value         the option to select (the Test resolves JSON null to a listed option)
     * @param listedOptions the options the screen must show (it may show more)
     * @return the text of the selected option
     */
    public static String selectStaticOption(By inputLocator, String dropdownName, String value, List<String> listedOptions) {
        return selectStatic(WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE),
                () -> DriverManager.getDriver().findElement(inputLocator), inputLocator.toString(),
                dropdownName, value, listedOptions);
    }

    /** {@link #selectStaticOption(By, String, String, List)} for an @FindBy field. */
    public static String selectStaticOption(WebElement input, String dropdownName, String value, List<String> listedOptions) {
        return selectStatic(WaitFactory.waitFor(input, WaitType.CLICKABLE), () -> input, input.toString(),
                dropdownName, value, listedOptions);
    }

    /**
     * SEARCHABLE dropdown (options come from a search). Types the full value one character at a time, waits for the
     * results, prints them in the order shown (top to bottom), checks that every result contains the typed value
     * (ignoring case), then clicks the result whose text equals the value and checks the field shows it. Stops at
     * the first problem: no value, a result that does not contain the value, the value not offered, or the
     * selection not taken.
     *
     * @param inputLocator the field's search input
     * @param value        the full value to search and select; null or empty fails
     * @return the text of the selected option
     */
    public static String selectSearchableOption(By inputLocator, String dropdownName, String value) {
        requireSearchValue(dropdownName, value);
        return selectSearchable(WaitFactory.waitFor(inputLocator, WaitType.CLICKABLE),
                () -> DriverManager.getDriver().findElement(inputLocator), inputLocator.toString(), dropdownName, value);
    }

    /** {@link #selectSearchableOption(By, String, String)} for an @FindBy field. */
    public static String selectSearchableOption(WebElement input, String dropdownName, String value) {
        requireSearchValue(dropdownName, value);
        return selectSearchable(WaitFactory.waitFor(input, WaitType.CLICKABLE), () -> input, input.toString(),
                dropdownName, value);
    }

    /**
     * STATIC MULTI-SELECT dropdown (a fixed list; the control has no input to type into, the panel stays open after
     * a pick and every picked value shows as a chip). Clicks the control open, prints the options, checks that every
     * option in {@code listedOptions} is shown, clicks each value in {@code values} by its exact text (a value already
     * shown as a chip is not clicked again, since a click would untick it), closes the panel with ESCAPE, then checks
     * the chips show exactly {@code values}. Stops at the first problem: no values, a listed option or a value not
     * shown, the panel not closing, or the chips differing from the values.
     *
     * @param control       the control that opens the panel
     * @param chips         the chips of the selected values (one element per chip)
     * @param values        the options to select, by their exact text
     * @param listedOptions the options the screen must show (it may show more)
     * @return the texts of the selected options, in the order of {@code values}
     */
    public static List<String> selectMultiOptions(By control, By chips, String dropdownName, List<String> values,
                                                  List<String> listedOptions) {
        return selectMulti(WaitFactory.waitFor(control, WaitType.CLICKABLE),
                () -> DriverManager.getDriver().findElements(chips), dropdownName, values, listedOptions);
    }

    /** {@link #selectMultiOptions(By, By, String, List, List)} for @FindBy fields (the chips as a List field). */
    public static List<String> selectMultiOptions(WebElement control, List<WebElement> chips, String dropdownName,
                                                  List<String> values, List<String> listedOptions) {
        return selectMulti(WaitFactory.waitFor(control, WaitType.CLICKABLE), () -> chips, dropdownName, values,
                listedOptions);
    }

    private static String selectStatic(WebElement input, Supplier<WebElement> field, String locator, String dropdownName,
                                       String value, List<String> listedOptions) {
        String wanted = value.trim();
        String label = dropdownName + " dropdown";

        ElementActions.clickElement(input);
        input.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        List<WebElement> options = readShownOptions();
        List<String> shown = optionTexts(options);
        logOptions(label, shown);
        requireListedShown(label, listedOptions, shown);

        String text = clickAndConfirm(requireOption(options, wanted, label, shown), field, locator, label, wanted);
        LoggerUtils.info(dropdownName + " selected: " + text);
        return text;
    }

    private static void requireSearchValue(String dropdownName, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Searchable dropdown '" + dropdownName + "' needs the full value to search; "
                    + "it received " + (value == null ? "null" : "an empty value") + ".");
        }
    }

    private static String selectSearchable(WebElement input, Supplier<WebElement> field, String locator,
                                           String dropdownName, String value) {
        String wanted = value.trim();
        String label = dropdownName + " search dropdown";

        ElementActions.clickElement(input);
        InputActions.enterDataCharWise(input, wanted);
        FluentWaitConfig.pause(1); // search debounce
        waitForMatchingSearchableOptions(wanted, 8000);

        List<WebElement> options = readShownOptions();
        List<String> shown = optionTexts(options);
        logOptions(label, shown);

        String wantedNormalized = normalizeWhitespace(wanted).toLowerCase();
        List<String> unrelated = new ArrayList<>();
        for (String text : shown) {
            if (!normalizeWhitespace(text).toLowerCase().contains(wantedNormalized)) {
                unrelated.add(text);
            }
        }
        if (!unrelated.isEmpty()) {
            throw new IllegalStateException(label + ": the search '" + wanted
                    + "' returned option(s) that do not contain it: " + formatOptions(unrelated) + ".");
        }

        String text = clickAndConfirm(requireOption(options, wanted, label, shown), field, locator, label, wanted);
        LoggerUtils.info(dropdownName + " search selected: " + text);
        return text;
    }

    private static List<String> selectMulti(WebElement control, Supplier<List<WebElement>> chips, String dropdownName,
                                            List<String> values, List<String> listedOptions) {
        String label = dropdownName + " multi-select dropdown";
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException(label + " needs at least one value to select; it received "
                    + (values == null ? "null" : "an empty list") + ".");
        }

        ElementActions.clickElement(control);
        List<WebElement> options = readShownOptions();
        List<String> shown = optionTexts(options);
        logOptions(label, shown);
        requireListedShown(label, listedOptions, shown);

        List<String> alreadyChosen = chipTexts(chips.get());
        List<String> selected = new ArrayList<>();
        for (String value : values) {
            String wanted = value.trim();
            if (containsIgnoreCase(alreadyChosen, wanted)) {
                selected.add(wanted);
                continue;
            }
            // The panel re-renders after each pick, so the options are read again before every click
            List<WebElement> current = readShownOptions();
            WebElement option = requireOption(current, wanted, label, optionTexts(current));
            selected.add(normalizeWhitespace(option.getText()));
            ElementActions.clickElement(option);
        }

        closeMenu(label);

        List<String> chipValues = chipTexts(chips.get());
        boolean sameValues = chipValues.size() == selected.size()
                && selected.stream().allMatch(value -> containsIgnoreCase(chipValues, value));
        if (!sameValues) {
            throw new IllegalStateException(label + ": the chips show " + chipValues
                    + " but the selected values are " + selected + ".");
        }
        LoggerUtils.info(dropdownName + " multi-select selected: " + selected);
        return selected;
    }

    /**
     * Closes an open option menu with ESCAPE and waits up to 3 s until no option is shown; nothing happens when no menu
     * is open. For forms where picking an option moves the focus to the next dropdown and opens its menu over the
     * fields below.
     */
    public static void closeMenu(String dropdownName) {
        new Actions(DriverManager.getDriver()).sendKeys(Keys.ESCAPE).perform();
        try {
            FluentWaitConfig.getWait(3, 250).until(driver ->
                    collectValidOptions(driver.findElements(SEARCHABLE_OPTIONS_BY)).isEmpty() ? Boolean.TRUE : null);
        } catch (TimeoutException stillOpen) {
            throw new IllegalStateException(dropdownName + ": the option menu did not close after ESCAPE.");
        }
    }

    // "<label> options (<n>): [...]"
    private static void logOptions(String label, List<String> shown) {
        LoggerUtils.info(label + " options (" + shown.size() + "): " + formatOptions(shown));
    }

    // Fails with the listed options the menu does not show
    private static void requireListedShown(String label, List<String> listedOptions, List<String> shown) {
        List<String> missing = notShown(listedOptions, shown);
        if (!missing.isEmpty()) {
            throw new IllegalStateException(label + " does not show the listed option(s) " + missing
                    + ". Listed: " + listedOptions + ". Shown: " + formatOptions(shown) + ".");
        }
    }

    // The option whose text equals the value; fails with the shown options when there is none
    private static WebElement requireOption(List<WebElement> options, String value, String label, List<String> shown) {
        WebElement option = optionWithText(options, value);
        if (option == null) {
            throw new IllegalStateException("Value '" + value + "' is not shown in " + label + ". Shown: "
                    + formatOptions(shown) + ".");
        }
        return option;
    }

    // The value of each chip; the chip's remove mark (x) after the value is not part of it
    private static List<String> chipTexts(List<WebElement> chips) {
        List<String> texts = new ArrayList<>();
        for (WebElement chip : chips) {
            texts.add(normalizeWhitespace(chip.getText()).replaceAll("[\\s×✕✖]+$", ""));
        }
        return texts;
    }

    private static boolean containsIgnoreCase(List<String> texts, String value) {
        String want = normalizeWhitespace(value);
        return texts.stream().anyMatch(text -> text.equalsIgnoreCase(want));
    }

    // The option elements of the open menu, one per option: the matcher hits a button and the label inside it,
    // so an element contained in another hit is dropped (a real duplicate option is kept and stays visible).
    @SuppressWarnings("unchecked")
    private static List<WebElement> readShownOptions() {
        List<WebElement> valid = waitForSearchableOptions();
        if (valid.size() < 2) {
            return valid;
        }
        Object outermost = ((JavascriptExecutor) DriverManager.getDriver()).executeScript(
                "var els = arguments[0];"
                + "return els.filter(function (e) { return !els.some(function (o) { return o !== e && o.contains(e); }); });",
                valid);
        return (List<WebElement>) outermost;
    }

    private static List<String> optionTexts(List<WebElement> options) {
        List<String> texts = new ArrayList<>();
        for (WebElement option : options) {
            texts.add(normalizeWhitespace(option.getText()));
        }
        return texts;
    }

    // The listed options the menu does not show (ignoring case and extra spaces)
    private static List<String> notShown(List<String> listed, List<String> shown) {
        List<String> missing = new ArrayList<>();
        for (String option : listed) {
            String want = normalizeWhitespace(option);
            if (shown.stream().noneMatch(text -> text.equalsIgnoreCase(want))) {
                missing.add(option);
            }
        }
        return missing;
    }

    private static WebElement optionWithText(List<WebElement> options, String value) {
        String want = normalizeWhitespace(value);
        for (WebElement option : options) {
            if (normalizeWhitespace(option.getText()).equalsIgnoreCase(want)) {
                return option;
            }
        }
        return null;
    }

    // Clicks the option and waits up to 3 s for the field to show the value; the caller logs the selection
    private static String clickAndConfirm(WebElement option, Supplier<WebElement> field, String locator, String label,
                                          String value) {
        String text = normalizeWhitespace(option.getText());
        ElementActions.clickElement(option);
        try {
            FluentWaitConfig.getWait(3, 250).until(driver -> isSelectCommitted(field, value) ? Boolean.TRUE : null);
        } catch (TimeoutException notTaken) {
            throw new IllegalStateException(label + ": clicked '" + text + "' but the field does not show it. Locator: "
                    + locator);
        }
        return text;
    }

    // "[a, b, c]", cut after OPTIONS_PRINT_LIMIT entries with the number left out
    private static String formatOptions(List<String> options) {
        if (options.size() <= OPTIONS_PRINT_LIMIT) {
            return options.toString();
        }
        List<String> head = options.subList(0, OPTIONS_PRINT_LIMIT);
        return "[" + String.join(", ", head) + ", ... +" + (options.size() - OPTIONS_PRINT_LIMIT) + " more]";
    }

    private static List<WebElement> collectNonSearchableDropdownOptionElements(WebElement dropdown) {
        List<WebElement> optionElements = new ArrayList<>();

        try {
            WebElement scope = resolveDropdownScope(dropdown);

            // 1) Native <select>
            if ("select".equalsIgnoreCase(dropdown.getTagName())) {
                Select select = new Select(dropdown);
                optionElements.addAll(select.getOptions());
                return optionElements;
            }

            String dropdownId = dropdown.getAttribute("id");
            String scopedAriaId = dropdownId != null ? dropdownId.trim() : "";

            // 2) aria-labelledby based dropdowns
            if (!scopedAriaId.isEmpty()) {
                optionElements.addAll(scope.findElements(By.xpath(
                        ".//*[@aria-labelledby='" + scopedAriaId + "']//*[self::button or self::a or self::li or @role='option' or self::option]"
                )));
                if (!optionElements.isEmpty()) {
                    return filterOutControlElement(optionElements, dropdown);
                }
            }

            // 3) ul[role='listbox'] dropdowns
            optionElements.addAll(scope.findElements(By.xpath(
                    ".//ul[@role='listbox']//*[self::li or @role='option' or self::button or self::a or self::option]"
            )));
            if (!optionElements.isEmpty()) {
                return filterOutControlElement(optionElements, dropdown);
            }

            // 4) Bootstrap dropdown menus
            optionElements.addAll(scope.findElements(By.xpath(
                    ".//div[contains(@class,'dropdown-menu') and contains(@class,'show')]//*[self::button or self::a or self::li or @role='option' or self::option]"
            )));
            if (!optionElements.isEmpty()) {
                return filterOutControlElement(optionElements, dropdown);
            }

            // 5) Generic fallback for supported non-searchable dropdown containers
            optionElements.addAll(scope.findElements(By.xpath(
                    ".//*[self::button or self::a or self::li or @role='option' or self::option]"
            )));

            return filterOutControlElement(optionElements, dropdown);

        } catch (Exception ignored) {
            return optionElements;
        }
    }

    private static List<WebElement> filterOutControlElement(List<WebElement> elements, WebElement dropdown) {
        List<WebElement> filtered = new ArrayList<>();
        for (WebElement element : elements) {
            try {
                if (element == null) {
                    continue;
                }
                if (element.equals(dropdown)) {
                    continue;
                }
                filtered.add(element);
            } catch (Exception ignored) {
                // ignore stale/invalid element
            }
        }
        return filtered;
    }

    private static WebElement resolveDropdownScope(WebElement dropdown) {
        // Try to keep searches scoped to the dropdown container to avoid pulling unrelated items.
        String[] scopeXPaths = new String[]{
                "./ancestor::*[contains(@class,'miui_select')][1]",
                "./ancestor::*[contains(@class,'custom-select')][1]",
                "./ancestor::*[contains(@class,'custom-dropdown')][1]",
                "./ancestor::*[contains(@class,'dropdown')][1]",
                "./ancestor::*[contains(@class,'listing-search-dropdown')][1]"
        };

        for (String xpath : scopeXPaths) {
            try {
                return dropdown.findElement(By.xpath(xpath));
            } catch (Exception ignored) {
                // try next scope
            }
        }
        return dropdown;
    }

    private static boolean isVisibleAndEnabled(WebElement element) {
        try {
            if (!element.isDisplayed()) {
                return false;
            }

            String ariaDisabled = element.getAttribute("aria-disabled");
            if ("true".equalsIgnoreCase(ariaDisabled)) {
                return false;
            }

            String disabled = element.getAttribute("disabled");
            if (disabled != null && !disabled.trim().isEmpty()) {
                return false;
            }

            String style = element.getAttribute("style");
            if (style != null && style.toLowerCase().contains("display: none")) {
                return false;
            }

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String extractDropdownText(WebElement element) {
        try {
            String text = element.getText();
            if (text == null || text.trim().isEmpty()) {
                text = element.getAttribute("title");
            }
            if (text == null || text.trim().isEmpty()) {
                text = element.getAttribute("textContent");
            }
            if (text == null) {
                return "";
            }

            return normalizeWhitespace(text);
        } catch (Exception e) {
            return "";
        }
    }

    private static String normalizeWhitespace(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

}
