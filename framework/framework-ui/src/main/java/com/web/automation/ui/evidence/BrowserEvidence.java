package com.web.automation.ui.evidence;

import com.web.automation.reporting.evidence.TestEvidence;
import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.ui.actions.ScreenshotUtils;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.ui.driver.BrowserSessions;
import com.web.automation.ui.driver.DriverFactory;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.ui.network.ApiResponseListener;
import com.web.automation.ui.quality.ConsoleErrors;
import org.openqa.selenium.WebDriver;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Browser evidence for the report: the API calls the page made (captured in the browser), and on failure the page's
 * console errors and a screenshot. A test with several browsers gets the evidence of each, labelled with its name.
 * Registered through ServiceLoader; does nothing on threads without a browser.
 */
public final class BrowserEvidence implements TestEvidence {

    private static final int MAX_CONSOLE_ERRORS = 30;

    // Re-attaches the interceptor first (a no-op when already present) so a page navigated during the test is covered too.
    // Calls made before the re-injection on a new page are not captured; re-attach after driver.get() in test code for those.
    @Override
    public List<ApiModel> collectApiCalls() {
        // The browser of this thread's run (suite parameter or -Dbrowser); not a JVM default that labels every call CHROME
        String runBrowser = BrowserSetup.getBrowser();
        String type = (runBrowser == null ? "unknown" : DriverFactory.BrowserSpec.parse(runBrowser).type()).toUpperCase(Locale.ROOT);
        List<ApiModel> calls = new ArrayList<>();
        for (BrowserSession session : sessions()) {
            String browser = sessions().size() == 1 ? type : type + " " + session.name();
            calls.addAll(session.observe(() -> {
                WebDriver driver = DriverManager.getDriver();
                ApiResponseListener.attach(driver, browser);
                return ApiResponseListener.collectApiModels(driver, browser);
            }));
        }
        return calls;
    }

    // Each page's console errors (ConsoleErrors: Chrome and Edge only), capped so one noisy page cannot flood the report
    @Override
    public List<String> collectConsoleErrors() {
        List<String> all = new ArrayList<>();
        for (BrowserSession session : sessions()) {
            String prefix = sessions().size() == 1 ? "" : "[" + session.name() + "] ";
            List<String> errors = session.observe(ConsoleErrors::all);
            errors.stream().limit(MAX_CONSOLE_ERRORS).forEach(error -> all.add(prefix + error));
            if (errors.size() > MAX_CONSOLE_ERRORS) {
                all.add(prefix + "... " + (errors.size() - MAX_CONSOLE_ERRORS) + " more errors not shown");
            }
        }
        return all;
    }

    // One picture; with several browsers they stand next to each other in it
    @Override
    public Optional<String> captureScreenshot(String testName) {
        List<BrowserSession> sessions = sessions();
        if (sessions.isEmpty()) {
            return Optional.empty();
        }
        if (sessions.size() == 1) {
            return Optional.ofNullable(sessions.get(0).observe(() -> ScreenshotUtils.captureAndAttach(testName)));
        }
        Map<String, BufferedImage> pictures = new LinkedHashMap<>();
        for (BrowserSession session : sessions) {
            byte[] png = session.observe(ScreenshotUtils::captureAsBytes);
            if (png != null) { // a crashed browser must not cost the picture of the others
                pictures.put(session.name(), decode(png));
            }
        }
        return pictures.isEmpty() ? Optional.empty() : Optional.ofNullable(ScreenshotUtils.saveAndAttach(SideBySideImage.of(pictures), testName));
    }

    @Override
    public void afterTest() {
        ApiResponseListener.clearThreadCache();
        ConsoleErrors.clear();
    }

    // Quits every open browser when the JVM stops before the suite finished
    @Override
    public void onAbort() {
        BrowserSessions.quitAll();
    }

    private static List<BrowserSession> sessions() {
        return BrowserSessions.ofTest();
    }

    private static BufferedImage decode(byte[] png) {
        try {
            return ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            throw new UncheckedIOException("The browser's screenshot is no picture", e);
        }
    }
}
