package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;

/**
 * Stands in for the clipboard on the current page, so a test can read what a "Copy" button copied without touching the
 * clipboard of the machine, or see what the page does when copying is refused. It covers
 * {@code navigator.clipboard.writeText} and lasts until the page reloads.
 *
 * <p>The copied text may be private (an invitation link), so nothing here logs it.</p>
 */
public final class ClipboardRecorder {

    private static final int COPY_TIMEOUT_SECONDS = 5;

    private static final String REPLACE_WRITE =
            "if (!navigator.clipboard) { return false; }" +
            "var refuse = arguments[0];" +
            "window.__copiedText = null;" +
            "Object.defineProperty(navigator.clipboard, 'writeText', { configurable: true, value: function (text) {" +
            "  if (refuse) { return Promise.reject(new DOMException('Write permission denied.', 'NotAllowedError')); }" +
            "  window.__copiedText = String(text);" +
            "  return Promise.resolve();" +
            "} });" +
            "return true;";

    private ClipboardRecorder() {
    }

    // From now on copying works and is recorded
    public static void start() {
        replaceWrite(false);
    }

    // From now on the browser refuses to copy, as when the visitor denied it
    public static void refuse() {
        replaceWrite(true);
    }

    // The last text the page copied since start(), waiting for it
    public static String awaitCopied() {
        try {
            return FluentWaitConfig.getWait(COPY_TIMEOUT_SECONDS, 100).until(driver -> (String) js().executeScript("return window.__copiedText;"));
        } catch (TimeoutException e) {
            throw new AssertionError("The page copied nothing within " + COPY_TIMEOUT_SECONDS + " s.", e);
        }
    }

    private static void replaceWrite(boolean refuse) {
        if (!Boolean.TRUE.equals(js().executeScript(REPLACE_WRITE, refuse))) {
            throw new UnsupportedOperationException("This page has no clipboard. Browsers offer it on https and localhost only.");
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
