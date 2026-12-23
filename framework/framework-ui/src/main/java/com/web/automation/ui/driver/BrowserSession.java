package com.web.automation.ui.driver;

import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.WebDriver;

import java.util.function.Supplier;

/**
 * One named browser of a test that needs several, for example two people using the app at the same time. Every action,
 * wait and check of the framework works on the calling thread's current browser; the steps given to a session work on
 * the session's browser instead, and the browser that was current before is current again afterwards, also after a
 * failure.
 *
 * <pre>{@code
 * BrowserSession guest = openBrowser("guest");
 * guest.run(() -> joinFlow.openLink(link));
 * String number = guest.call(joinFlow::number);
 * }</pre>
 *
 * <p>{@code BrowserSetup} opens and closes sessions; a test never quits one itself.</p>
 */
public final class BrowserSession {

    private final String name;
    private final WebDriver driver;

    public BrowserSession(String name, WebDriver driver) {
        this.name = name;
        this.driver = driver;
    }

    // Names the browser in the log and in the failure evidence
    public String name() {
        return name;
    }

    public void run(Runnable steps) {
        call(() -> {
            steps.run();
            return null;
        });
    }

    // Runs the steps in this browser and returns their result
    public <T> T call(Supplier<T> steps) {
        LoggerUtils.info("Browser: " + name);
        return observe(steps);
    }

    // As call, without a line in the log; for collecting evidence
    public <T> T observe(Supplier<T> steps) {
        WebDriver before = DriverManager.getDriver();
        DriverManager.setDriver(driver);
        try {
            return steps.get();
        } finally {
            DriverManager.setDriver(before);
        }
    }

    void quit() {
        driver.quit();
    }
}
