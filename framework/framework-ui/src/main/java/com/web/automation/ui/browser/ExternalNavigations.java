package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;

import java.util.ArrayList;
import java.util.List;

/**
 * Records navigations the page hands to another program (mailto:, tel:, sms:, app schemes) instead of letting them
 * run, so a test can check a "send email" or "call" action without a mail client or dialer opening on the machine.
 *
 * <p>It listens to the Navigation API {@code navigate} event of the current page and cancels every navigation whose
 * URL is not http(s). Covers {@code location.href = ...}, {@code location.assign(...)} and same-window links; a link
 * with {@code target="_blank"} opens a new window and is not seen, so check its {@code href} instead. Recording lasts
 * until the page reloads or navigates to another document.
 */
public final class ExternalNavigations {

    private static final String START_SCRIPT =
            "if (!('navigation' in window)) { return false; }" +
            "if (!window.__externalNavigations) {" +
            "  window.__externalNavigations = [];" +
            "  navigation.addEventListener('navigate', function (e) {" +
            "    var url = e.destination.url;" +
            "    if (!/^https?:/i.test(url)) { window.__externalNavigations.push(url); e.preventDefault(); }" +
            "  });" +
            "} else {" +
            "  window.__externalNavigations.length = 0;" +
            "}" +
            "return true;";

    private static final String READ_SCRIPT = "return window.__externalNavigations ? window.__externalNavigations.slice() : null;";

    private ExternalNavigations() {
    }

    // Starts recording on the current page, clearing anything recorded before
    public static void startRecording() {
        Object supported = js().executeScript(START_SCRIPT);
        if (!Boolean.TRUE.equals(supported)) {
            throw new UnsupportedOperationException("This browser has no Navigation API, so external navigations cannot be recorded.");
        }
        LoggerUtils.info("Recording external navigations (mailto:, tel:, ...) on the current page");
    }

    // The external URLs the page tried to open since recording started, in order
    public static List<String> recorded() {
        Object urls = js().executeScript(READ_SCRIPT);
        if (urls == null) {
            throw new IllegalStateException("External navigations are not being recorded on this page. "
                    + "Call startRecording() after the page has loaded; a reload ends the recording.");
        }
        List<String> result = new ArrayList<>();
        for (Object url : (List<?>) urls) {
            result.add(String.valueOf(url));
        }
        return result;
    }

    // Waits for the first external navigation and returns its URL
    public static String awaitFirst(int timeoutSeconds) {
        try {
            return FluentWaitConfig.getWait(timeoutSeconds).until(driver -> {
                List<String> urls = recorded();
                return urls.isEmpty() ? null : urls.get(0);
            });
        } catch (TimeoutException e) {
            throw new AssertionError("The page did not try to open an external URL within " + timeoutSeconds + " s.", e);
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
