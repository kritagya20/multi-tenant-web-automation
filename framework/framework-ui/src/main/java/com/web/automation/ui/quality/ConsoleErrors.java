package com.web.automation.ui.quality;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;
import org.testng.SkipException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The errors the page logged to its browser console: uncaught exceptions, failed loads, blocked resources. Chrome and
 * Edge only (DriverFactory asks them to keep the console log); other browsers have no console log API in WebDriver.
 *
 * <p>Reading the browser's log empties it, so every reader goes through this class, which keeps what it read for the
 * rest of the test. The failure report uses the same list.</p>
 *
 * <p>Known errors are allowed by name in configuration, one regular expression per defect:
 * {@code framework.quality.console.allow.<defectName>: "<regex>"}. The name says which defect the error stands for, so
 * an allowed error is never anonymous.</p>
 */
public final class ConsoleErrors {

    public static final String ALLOW_PREFIX = "framework.quality.console.allow.";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault());
    // By browser, because a test may use several
    private static final ThreadLocal<Map<WebDriver, List<String>>> READ = ThreadLocal.withInitial(IdentityHashMap::new);

    private ConsoleErrors() {
    }

    // Every console error of the current browser in this test so far, oldest first, as "HH:mm:ss.SSS <message>"
    public static List<String> all() {
        WebDriver driver = DriverManager.getDriver();
        List<String> errors = READ.get().computeIfAbsent(driver, key -> new ArrayList<>());
        if (driver instanceof ChromiumDriver) {
            for (LogEntry entry : driver.manage().logs().get(LogType.BROWSER)) {
                if (entry.getLevel().intValue() >= Level.SEVERE.intValue()) {
                    errors.add(TIME.format(Instant.ofEpochMilli(entry.getTimestamp())) + " " + entry.getMessage());
                }
            }
        }
        return List.copyOf(errors);
    }

    /**
     * Fails unless the page logged no console error since the test began, apart from the allowed ones. The allowed
     * errors that did occur are logged with their defect name. Skips the test on a browser without a console log,
     * because a check that cannot look must not pass.
     */
    public static void verifyNone(String label) {
        if (!(DriverManager.getDriver() instanceof ChromiumDriver)) {
            throw new SkipException(label + ": console errors can only be read in Chrome or Edge.");
        }
        Map<String, Pattern> allowed = allowed(RunContextHolder.current().config());
        List<String> errors = all();
        for (String line : errors) {
            String defect = allowedBy(line, allowed);
            if (defect != null) {
                LoggerUtils.info(label + ": allowed console error (" + defect + "): " + line);
            }
        }
        List<String> unexpected = unexpected(errors, allowed);
        Verify.isTrue(label + " has no console errors"
                + (unexpected.isEmpty() ? "" : " (found " + unexpected.size() + "): " + String.join(" | ", unexpected)),
                unexpected.isEmpty());
    }

    // Forgets what was read; called once per test when its evidence has been collected
    public static void clear() {
        READ.remove();
    }

    // The allow-list of the given configuration: defect name -> pattern; a pattern that does not compile is an error
    static Map<String, Pattern> allowed(Config config) {
        Map<String, Pattern> allowed = new LinkedHashMap<>();
        for (String key : config.keysWithPrefix(ALLOW_PREFIX)) {
            String regex = config.require(key);
            try {
                allowed.put(key.substring(ALLOW_PREFIX.length()), Pattern.compile(regex));
            } catch (PatternSyntaxException e) {
                throw new ConfigException("Config key '" + key + "' for " + config.description()
                        + " must be a regular expression, but is '" + regex + "': " + e.getDescription());
            }
        }
        return allowed;
    }

    // The errors no allowed pattern matches, in order
    static List<String> unexpected(List<String> errors, Map<String, Pattern> allowed) {
        return errors.stream().filter(line -> allowedBy(line, allowed) == null).toList();
    }

    private static String allowedBy(String line, Map<String, Pattern> allowed) {
        for (Map.Entry<String, Pattern> entry : allowed.entrySet()) {
            if (entry.getValue().matcher(line).find()) {
                return entry.getKey();
            }
        }
        return null;
    }
}
