package com.web.automation.ui.browser;

import com.web.automation.core.context.RunContextHolder;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.wait.WaitType;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.FluentWait;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BrowserActions {

    // CSS selectors of the app's loading indicators; waitForPageReady waits until none is showing. Blank skips the check.
    public static final String LOADER_SELECTORS_KEY = "framework.ui.loaderSelectors";
    // Executes a JavaScript snippet on the current page and returns the result
    private static Object executeScript(String script) {
        return ((JavascriptExecutor) DriverManager.getDriver()).executeScript(script);
    }

    // Executes a JavaScript snippet on the given driver instance and returns the result
    private static Object executeScript(WebDriver driver, String script) {
        return ((JavascriptExecutor) driver).executeScript(script);
    }

    // Executes a JavaScript snippet and returns result as Boolean, defaults to true on error
    private static boolean executeScriptAsBoolean(WebDriver driver, String script) {
        try {
            return (Boolean) ((JavascriptExecutor) driver).executeScript(script);
        } catch (Exception e) {
            return true;
        }
    }


    /**
     * Runs the script in every page this tab loads from now on, before the page's own scripts (Chrome and Edge only).
     * Use it to set up what a page reads at start-up, for example to take away a browser feature and see how the page
     * copes without it. Pages already open are not affected: reload to apply it.
     */
    public static void runBeforeEveryPageLoad(String script) {
        WebDriver driver = DriverManager.getDriver();
        if (!(driver instanceof org.openqa.selenium.chromium.ChromiumDriver chromium)) {
            throw new UnsupportedOperationException("Scripts before page load are supported on Chrome and Edge only.");
        }
        chromium.executeCdpCommand("Page.addScriptToEvaluateOnNewDocument", java.util.Map.of("source", script));
    }

    // Handles and dismisses any unexpected alert present on the page
    public static void handleUnexpectedAlert() {
        try {
            WebDriver driver = DriverManager.getDriver();
            Alert alert = driver.switchTo().alert();
            LoggerUtils.debugger("Unexpected alert found: " + alert.getText());
            alert.accept();
        } catch (NoAlertPresentException e) {
            // No alert present — nothing to do
        }
    }

    // Disables the browser's beforeunload dialog to prevent popups on navigation
    public static void disableUnloadDialog(WebDriver driver) {
        try {
            executeScript(driver,
                    "window.onbeforeunload=null;" +
                            "window.addEventListener('beforeunload',e=>{e.returnValue='';});"
            );
        } catch (Exception ignored) {}
    }

    // Refreshes the current page and waits for it to be fully ready
    public static void refreshBrowser() {
        try {
            DriverManager.getDriver().navigate().refresh();
            waitForPageReady();
        } catch (Exception e) {
            LoggerUtils.error("Failed to refresh browser: " + e.getMessage(), e);
        }
    }
    // Navigates back using browser native back button and waits for page to stabilize
    public static void navigateBack() {
        try {
            WebDriver driver = DriverManager.getDriver();

            handleUnexpectedAlert(); // safety

            driver.navigate().back();

            waitForPageReady(); // reuse your existing smart wait

            LoggerUtils.debugger("Navigated back successfully");

        } catch (Exception e) {
            LoggerUtils.error("Failed to navigate back: " + e.getMessage(), e);
        }
    }

    public static void waitForPageReady() {

        FluentWait<WebDriver> wait = FluentWaitConfig.getWait();

        // 1. DOM ready
        wait.until(driver ->
                executeScript(driver, "return document.readyState").equals("complete"));

        // 2. Framework readiness
        wait.until(driver ->
                executeScriptAsBoolean(driver,
                        "return (" +
                                "document.querySelector('#__next') !== null || " +
                                "document.querySelector('#root') !== null || " +
                                "document.querySelector('[ng-version]') !== null || " +
                                "typeof jQuery === 'undefined' || jQuery.active === 0" +
                                ")"));

        // 3. STABLE NETWORK
        wait.until(driver -> {
            Long before = (Long) executeScript(driver,
                    "return window.performance.getEntriesByType('resource').length");

            try { Thread.sleep(1000); } catch (Exception ignored) {}

            Long after = (Long) executeScript(driver,
                    "return window.performance.getEntriesByType('resource').length");

            return before.equals(after);
        });

        // 4. STABLE DOM
        wait.until(driver -> {
            int stableCount = 0;

            for (int i = 0; i < 3; i++) {
                String dom1 = (String) executeScript(driver,
                        "return document.body.innerText.length + '-' + document.body.childElementCount");

                try { Thread.sleep(300); } catch (Exception ignored) {}

                String dom2 = (String) executeScript(driver,
                        "return document.body.innerText.length + '-' + document.body.childElementCount");

                if (dom1.equals(dom2)) {
                    stableCount++;
                } else {
                    stableCount = 0;
                }

                if (stableCount >= 2) return true;
            }

            return false;
        });

        // 5. LOADERS GONE: no element matching the app's loader selectors is still showing
        String loaderSelectors = RunContextHolder.current().config().getNonBlank(LOADER_SELECTORS_KEY).orElse(null);
        if (loaderSelectors == null) {
            return;
        }
        wait.until(driver -> {
            try {
                return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
                        "return !Array.from(document.querySelectorAll(arguments[0])).some(function (el) {"
                                + "  var style = window.getComputedStyle(el);"
                                + "  return style.display !== 'none' && style.visibility !== 'hidden' && style.opacity !== '0';"
                                + "});", loaderSelectors));
            } catch (JavascriptException e) {
                throw new IllegalStateException("Config key '" + LOADER_SELECTORS_KEY + "' is not a valid CSS selector list: "
                        + loaderSelectors, e);
            }
        });
    }

    // Waits for the page DOM readyState to reach complete using WaitFactory
    public static void waitForPageToLoad() {
        try {
            WaitFactory.waitForCondition(
                    d -> executeScript(d, "return document.readyState").equals("complete")
            );
        } catch (TimeoutException e) {
            LoggerUtils.warn("Page load timed out");
        }
    }

    // It will return URL of the focused page
    public static String getCurrentPageURL(){

        String currentUrl = "";

        try{
            currentUrl =  DriverManager.getDriver().getCurrentUrl();
        }catch (Exception e){
            currentUrl = "URL not found";
            LoggerUtils.error("Failed to get URL of the page",e);
        }

        return currentUrl;
    }

    // To verify current URL
    public static boolean verifyCurrentUrl(String currUrl){

        return (currUrl.equals(getCurrentPageURL()));

    }

    // Used to close tab/tabs
    public static void closeTabs(String urlOfTabToKeep) {

        LoggerUtils.debugger("current tab: " + getCurrentPageURL());
        WebDriver driver = DriverManager.getDriver();

        // To store all window ids
        List<String> allWindowIds = new ArrayList<>(driver.getWindowHandles());

        String targetWindow = null;

        // Tab that we want to keep
        for (String windowId : allWindowIds) {
            driver.switchTo().window(windowId);
            if (driver.getCurrentUrl().equalsIgnoreCase(urlOfTabToKeep)) {
                targetWindow = windowId;
                break;
            }
        }


        // If the tab with url not available then to print log message
        if (targetWindow == null) {
            LoggerUtils.error("No tab found with URL: " + urlOfTabToKeep);
            return;
        }

        // Close all other tabs
        for (String windowId : allWindowIds) {
            if (!windowId.equals(targetWindow)) {
                driver.switchTo().window(windowId);
                driver.close();
            }
        }

        driver.switchTo().window(targetWindow);
    }

    // To navigate particular tab with driver focus
    public static void switchToTab(String targetURL){

        WebDriver driver = DriverManager.getDriver();

        List<String> allWindowIds = new ArrayList<>(driver.getWindowHandles());

        String targetWindow = null;

        for(String windowId : allWindowIds){
            if(windowId.contains(targetURL)){
                targetWindow = windowId;

                driver.switchTo().window(targetWindow);
                return;
            }
        }

        LoggerUtils.error("No tab available with the URL : " + targetURL);
    }


    public static void switchToTabWithTitle(String expectedTitle) {
        WebDriver driver = DriverManager.getDriver();
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));

        long endTime = System.currentTimeMillis() + 15000;

        while (System.currentTimeMillis() < endTime) {
            for (String tab : driver.getWindowHandles()) {
                driver.switchTo().window(tab);

                String actualTitle = driver.getTitle();

                if (actualTitle != null &&
                        actualTitle.toLowerCase().contains(expectedTitle.toLowerCase())) {

                    LoggerUtils.debugger("Switched to tab with title: " + actualTitle);
                    return;
                }
            }

            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {}
        }

        throw new RuntimeException(
                "No tab found with title: " + expectedTitle +
                        " | Last seen title: " + driver.getTitle()
        );
    }

    public static void closeAllTabsExceptParent() {

        WebDriverWait wait = new WebDriverWait(
                DriverManager.getDriver(),
                Duration.ofSeconds(15)
        );

        wait.until(driver ->
                driver.getWindowHandles().size() == 2
        );

        WebDriver driver = DriverManager.getDriver();

        String parentWindow = driver.getWindowHandle();

        Set<String> allTabs = new HashSet<>(driver.getWindowHandles());


        for (String tab : allTabs) {

            if (!tab.equals(parentWindow)) {

                try {

                    driver.switchTo().window(tab);

                    LoggerUtils.debugger(
                            "Closing Tab URL: " + driver.getCurrentUrl()
                    );

                    driver.close();

                } catch (Exception e) {

                    LoggerUtils.error(
                            "Failed To Close Tab: " + e.getMessage()
                    );
                }
            }
        }

        driver.switchTo().window(parentWindow);

        LoggerUtils.debugger("Returned To Parent Tab");
    }


    public static String getCurrentPageTitle () {
        return DriverManager.getDriver().getTitle();
    }

    /**
     * Clicks an element that opens a print view / PDF in a NEW TAB (e.g. "Print Allocation Slip") and guarantees
     * the run resumes on the original application tab:
     * <ol>
     *   <li>records the app tab + every tab open BEFORE the click (never infers the app tab afterwards);</li>
     *   <li>stubs {@code window.print()} so a native print dialog cannot block WebDriver;</li>
     *   <li>waits up to {@code newTabTimeoutSec} for new tab(s), closes each under a 5 s page-load cap — a
     *       loading PDF viewer otherwise blocks switching for the full page-load timeout (looks like a hang);</li>
     *   <li>switches back to the app tab.</li>
     * </ol>
     * Logs one line: {@code "<label>: N new tab(s) closed, window.print() calls=M, resumed on the app tab"}.
     *
     * @return number of new tabs that were opened (and closed) by the click
     */
    public static int clickAndCloseNewTabs(By clickable, String label, int newTabTimeoutSec) {
        WebDriver driver = DriverManager.getDriver();
        String appTab = driver.getWindowHandle();
        Set<String> before = new HashSet<>(driver.getWindowHandles());
        executeScript(driver, "window.__printCalls = 0; window.print = function () { window.__printCalls++; };");

        ElementActions.clickElement(WaitFactory.waitFor(clickable, WaitType.CLICKABLE), label);

        Set<String> opened = new HashSet<>();
        long deadline = System.currentTimeMillis() + newTabTimeoutSec * 1000L;
        while (System.currentTimeMillis() < deadline) {
            opened = new HashSet<>(driver.getWindowHandles());
            opened.removeAll(before);
            if (!opened.isEmpty()) {
                break;
            }
            FluentWaitConfig.pause(1);
        }
        for (String tab : opened) {
            closeTabSafely(driver, tab);
        }
        driver.switchTo().window(appTab);
        Object printCalls = executeScript(driver, "return window.__printCalls || 0;");
        LoggerUtils.info(label + ": " + opened.size() + " new tab(s) closed, window.print() calls=" + printCalls
                + ", resumed on the app tab");
        return opened.size();
    }

    // Switches to a print/PDF tab and closes it with a 5 s page-load cap (restored afterwards).
    private static void closeTabSafely(WebDriver driver, String tab) {
        WebDriver.Timeouts timeouts = driver.manage().timeouts();
        Duration original = timeouts.getPageLoadTimeout();
        timeouts.pageLoadTimeout(Duration.ofSeconds(5));
        try {
            try {
                driver.switchTo().window(tab);
            } catch (RuntimeException slowPdf) {
                LoggerUtils.warn("Print tab still loading when switching (" + slowPdf.getClass().getSimpleName() + "); closing anyway");
            }
            driver.close();
        } catch (RuntimeException e) {
            LoggerUtils.warn("Could not close print tab " + tab + ": " + e.getMessage());
        } finally {
            timeouts.pageLoadTimeout(original);
        }
    }

}