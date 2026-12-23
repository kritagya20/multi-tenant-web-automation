package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;

/**
 * Stands in for the share menu of a phone ({@code navigator.share}) on the current page. A page usually offers sharing
 * only where the browser has it, so start this before the page draws its share button. It lasts until the page reloads.
 *
 * <p>The shared address may be private, so nothing here logs it.</p>
 */
public final class ShareSheetRecorder {

    private static final int SHARE_TIMEOUT_SECONDS = 5;

    private static final String REPLACE_SHARE =
            "window.__sharedUrl = null;" +
            "Object.defineProperty(navigator, 'share', { configurable: true, value: function (data) {" +
            "  window.__sharedUrl = String(data.url);" +
            "  return Promise.resolve();" +
            "} });";

    private ShareSheetRecorder() {
    }

    public static void start() {
        js().executeScript(REPLACE_SHARE);
    }

    // The last address the page shared since start(), waiting for it
    public static String awaitSharedUrl() {
        try {
            return FluentWaitConfig.getWait(SHARE_TIMEOUT_SECONDS, 100).until(driver -> (String) js().executeScript("return window.__sharedUrl;"));
        } catch (TimeoutException e) {
            throw new AssertionError("The page shared nothing within " + SHARE_TIMEOUT_SECONDS + " s.", e);
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
