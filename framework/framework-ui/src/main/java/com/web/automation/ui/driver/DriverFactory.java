package com.web.automation.ui.driver;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Creates configured browsers. The driver binary of each browser type is resolved once per JVM (not once per test),
 * which matters when many tests or parallel threads start browsers.
 */
public final class DriverFactory {

    /** Browser type and window mode parsed from the run parameter, e.g. "chrome-headless" or "edge-normal". */
    public record BrowserSpec(String type, boolean headless) {

        private static final Set<String> TYPES = Set.of("chrome", "firefox", "edge");

        public BrowserSpec {
            if (!TYPES.contains(type)) {
                throw new IllegalArgumentException("Unsupported browser '" + type + "'. Supported: " + TYPES);
            }
        }

        // "chrome", "chrome-headless" and "chrome-normal" style values; headless unless "-normal"
        public static BrowserSpec parse(String value) {
            String text = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
            int dash = text.indexOf('-');
            String type = dash < 0 ? text : text.substring(0, dash);
            String mode = dash < 0 ? "headless" : text.substring(dash + 1);
            if (!mode.equals("headless") && !mode.equals("normal")) {
                throw new IllegalArgumentException("Browser mode must be 'headless' or 'normal' but is '" + mode + "' in '" + value + "'.");
            }
            return new BrowserSpec(type, mode.equals("headless"));
        }

        // The canonical text, e.g. "chrome-headless"
        public String label() {
            return type + (headless ? "-headless" : "-normal");
        }
    }

    private static final ConcurrentHashMap<String, Boolean> RESOLVED_BINARIES = new ConcurrentHashMap<>();

    private DriverFactory() {
    }

    // A new browser of the given type, sized 1920x1080 when headless and maximised otherwise
    public static WebDriver create(BrowserSpec spec) {
        resolveDriverBinary(spec.type());
        WebDriver driver;
        switch (spec.type()) {
            case "firefox":
                driver = new FirefoxDriver(firefoxOptions(spec.headless()));
                break;
            case "edge":
                try {
                    driver = new EdgeDriver(edgeOptions(spec.headless()));
                } catch (RuntimeException e) {
                    throw new IllegalStateException("EdgeDriver initialisation failed. Verify network access and that Microsoft Edge is installed.", e);
                }
                break;
            default:
                driver = new ChromeDriver(chromeOptions(spec.headless()));
                break;
        }
        if (spec.headless()) {
            driver.manage().window().setSize(new Dimension(1920, 1080));
            ((JavascriptExecutor) driver).executeScript("window.resizeTo(1980,1080);");
        } else {
            driver.manage().window().maximize();
        }
        return driver;
    }

    // Downloads or locates the driver binary for the browser type once per JVM
    private static void resolveDriverBinary(String type) {
        RESOLVED_BINARIES.computeIfAbsent(type, key -> {
            switch (key) {
                case "firefox":
                    WebDriverManager.firefoxdriver().setup();
                    break;
                case "edge":
                    WebDriverManager.edgedriver().browserVersion("stable").setup();
                    break;
                default:
                    WebDriverManager.chromedriver().setup();
                    break;
            }
            return Boolean.TRUE;
        });
    }

    private static FirefoxOptions firefoxOptions(boolean headless) {
        FirefoxOptions options = new FirefoxOptions();
        if (headless) {
            options.addArguments("--headless");
        }
        options.addArguments("--width=1920", "--height=1080");
        options.addPreference("media.volume_scale", "0.0");
        options.addPreference("browser.cache.disk.enable", false);
        options.addPreference("browser.sessionhistory.max_total_viewers", 0);
        return options;
    }

    private static EdgeOptions edgeOptions(boolean headless) {
        EdgeOptions options = new EdgeOptions();
        if (headless) {
            options.addArguments("--headless=new");
        }
        options.addArguments(chromiumArguments());
        options.setExperimentalOption("prefs", chromiumPasswordManagerPrefs());
        options.setCapability("goog:loggingPrefs", consoleLogging());
        return options;
    }

    private static ChromeOptions chromeOptions(boolean headless) {
        ChromeOptions options = new ChromeOptions();
        options.addArguments(chromiumArguments());
        options.setExperimentalOption("prefs", chromiumPasswordManagerPrefs());
        if (headless) {
            options.addArguments("--headless=new");
        }
        options.setCapability("goog:loggingPrefs", consoleLogging());
        return options;
    }

    // Shared Chromium flags. The disabled features suppress the native "password found in a data breach" dialog and
    // the autofill UI, which steal focus after login and block the next interaction. --disable-gpu is left out on
    // purpose: the new headless mode does not need it, and it turns off WebGL, so canvas and 3D pages do not render.
    private static String[] chromiumArguments() {
        return new String[]{
                "--window-size=1920,1080",
                "--no-sandbox",
                "--disable-dev-shm-usage",
                "--disable-extensions",
                "--disable-background-networking",
                "--no-first-run",
                "--dns-prefetch-disable",
                "--disable-features=PasswordLeakDetection,PasswordManagerOnboarding,AutofillServerCommunication,PasswordChangeInSettings,SafetyCheckPasswords"
        };
    }

    // Keeps the page's console errors (uncaught exceptions, failed loads) so a failed test can report them
    private static LoggingPreferences consoleLogging() {
        LoggingPreferences logPrefs = new LoggingPreferences();
        logPrefs.enable(LogType.BROWSER, Level.SEVERE);
        return logPrefs;
    }

    // Turns off the password manager, its leak-detection check and autofill; changes no real credential
    private static Map<String, Object> chromiumPasswordManagerPrefs() {
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("credentials_enable_service", false);
        prefs.put("profile.password_manager_enabled", false);
        prefs.put("profile.password_manager_leak_detection", false);
        prefs.put("autofill.profile_enabled", false);
        return prefs;
    }
}
