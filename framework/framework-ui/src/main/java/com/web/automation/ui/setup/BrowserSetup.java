package com.web.automation.ui.setup;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.context.RunParameters;
import com.web.automation.core.execution.TestExecutionValidator;
import com.web.automation.core.execution.TestMetaData;
import com.web.automation.data.manager.TestDataManager;
import com.web.automation.database.connection.DbTargetResolver;
import com.web.automation.test_setup.ExecutionContextSetup;
import com.web.automation.ui.browser.BrowserNetwork;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.ui.driver.BrowserSessions;
import com.web.automation.ui.driver.DriverFactory;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.network.ApiResponseListener;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;
import org.testng.ITestResult;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * Root of every UI test class: one browser per test method, opened on the configured base URL. Browser and network
 * profile come from the run parameters (no defaults here). An app that must prepare the browser first
 * extends this class and overrides {@link #prepareBrowser(WebDriver, RunContext)}. A test that needs more than one
 * browser opens the others with {@link #openBrowser(String)}; all of them are closed after the test.
 */
public class BrowserSetup extends ExecutionContextSetup {

    // Browser name of the run the calling thread belongs to, or null when no run is bound (for example at suite start)
    public static String getBrowser() {
        return runParameterOrNull(RunParameters.BROWSER);
    }

    // Network profile of the run the calling thread belongs to, or null when no run is bound
    public static String getNetwork() {
        return runParameterOrNull(RunParameters.NETWORK);
    }

    private static String runParameterOrNull(String name) {
        RunContext run = RunContextHolder.currentOrNull();
        return run == null ? null : run.parameter(name).orElse(null);
    }

    // Starts the browser for one test method. Runs after CoreSetup has attached the run context to this thread.
    @BeforeMethod(alwaysRun = true)
    public void startBrowserSession(Method testMethod) {
        RunContext run = RunContextHolder.currentOrNull();
        if (run == null) {
            // CoreSetup could not bind a run (invalid parameters or configuration); that failure is already reported
            throw new SkipException("No run context is bound, so no browser is started. See the first setup failure.");
        }

        // Evaluate @TestInfo eligibility BEFORE launching the browser: an excluded test is skipped without
        // the wasteful launch-then-kill cycle.
        TestMetaData meta = TestExecutionValidator.readFromAnnotation(testMethod);
        TestExecutionValidator.validate(meta);

        DriverManager.setDriver(startBrowser(mainBrowserName(), run));
        loadApp(run);
    }

    /** What the browser of each test is called in the log and evidence, next to the ones opened with openBrowser. */
    protected String mainBrowserName() {
        return "main";
    }

    // The browser every test starts with, for a test that uses several
    protected final BrowserSession mainBrowser() {
        return BrowserSessions.ofTest().get(0);
    }

    /**
     * Opens another browser for the running test, prepared like the first one and on the same page. It shares nothing
     * with the others (cookies, storage), as on another person's device. The current browser stays the current one.
     */
    protected final BrowserSession openBrowser(String name) {
        RunContext run = RunContextHolder.current();
        startBrowser(name, run);
        List<BrowserSession> open = BrowserSessions.ofTest();
        BrowserSession session = open.get(open.size() - 1);
        session.run(() -> loadApp(run));
        return session;
    }

    // Registered at once, so it is closed even when the app then fails to load
    private static WebDriver startBrowser(String name, RunContext run) {
        WebDriver driver = DriverFactory.create(browserSpec(run));
        BrowserSessions.add(new BrowserSession(name, driver));
        return driver;
    }

    // Prepares the current browser and opens the app in it
    private void loadApp(RunContext run) {
        WebDriver driver = DriverManager.getDriver();
        prepareBrowser(driver, run);
        applyNetworkProfile(driver, run.requireParameter(RunParameters.NETWORK));

        driver.get(baseUrl(run));
        DriverFactory.BrowserSpec browser = browserSpec(run);
        ApiResponseListener.attach(driver, browser.type());
        LoggerUtils.info(browser.label() + " browser initialized and URL launched.");
    }

    private static DriverFactory.BrowserSpec browserSpec(RunContext run) {
        return DriverFactory.BrowserSpec.parse(run.requireParameter(RunParameters.BROWSER));
    }

    /**
     * Runs after the browser starts and before the first page loads. Does nothing here: an app whose browser needs
     * preparing (for example a session seeded into localStorage) overrides it in its own base class. The framework
     * knows no tenant and no session.
     */
    protected void prepareBrowser(WebDriver driver, RunContext run) {
    }

    @AfterMethod(alwaysRun = true)
    public void stopBrowserSession(ITestResult result) {
        try {
            TestDataManager.clearTestDataCache();
            // Excluded tests skip startBrowserSession before a driver is created, so there may be nothing to quit
            BrowserSessions.quitOfTest();
            DbTargetResolver.clearOverride();
        } catch (Exception e) {
            LoggerUtils.error("Error while closing browser session", e);
        }
    }

    // ui.baseUrl of the run
    private static String baseUrl(RunContext run) {
        return run.config().require("ui.baseUrl");
    }

    // Throttles the network of Chromium browsers; other browsers only support "normal"
    private static void applyNetworkProfile(WebDriver driver, String networkType) {
        String profile = networkType.toLowerCase(Locale.ROOT);
        if (!(driver instanceof ChromiumDriver)) {
            if (!profile.equals("normal")) {
                LoggerUtils.warn("Network throttling is supported only for Chromium browsers. Ignoring network profile: " + networkType);
            }
            return;
        }
        switch (profile) {
            case "slow3g":
                BrowserNetwork.slow3G();
                LoggerUtils.info("Applied network profile : Slow 3G");
                break;
            case "fast3g":
                BrowserNetwork.fast3G();
                LoggerUtils.info("Applied network profile : Fast 3G");
                break;
            case "4g":
                BrowserNetwork.fourG();
                LoggerUtils.info("Applied network profile : 4G");
                break;
            case "offline":
                BrowserNetwork.goOffline();
                LoggerUtils.info("Applied network profile : Offline");
                break;
            default:
                BrowserNetwork.resetNetwork();
                LoggerUtils.info("Applied network profile : Normal");
                break;
        }
    }
}
