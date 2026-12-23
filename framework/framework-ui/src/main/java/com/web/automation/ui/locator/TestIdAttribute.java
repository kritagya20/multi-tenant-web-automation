package com.web.automation.ui.locator;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.context.RunContextHolder;

import java.util.regex.Pattern;

/**
 * The HTML attribute an app puts its test ids in ({@code framework.ui.testIdAttribute}; framework.yml sets
 * {@code data-testid}, an app whose frontend uses another attribute overrides it in its app.yml). Locator builders read it
 * from the run bound to the calling thread.
 */
public final class TestIdAttribute {

    public static final String KEY = "framework.ui.testIdAttribute";

    // An attribute name only: the value is placed into XPath and CSS selectors as it is
    private static final Pattern ATTRIBUTE_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*");

    private TestIdAttribute() {
    }

    // The test-id attribute of the current run
    public static String name() {
        return from(RunContextHolder.current().config());
    }

    // The test-id attribute configured in the given configuration
    public static String from(Config config) {
        String name = config.require(KEY).trim();
        if (!ATTRIBUTE_NAME.matcher(name).matches()) {
            throw new ConfigException("Config key '" + KEY + "' for " + config.description()
                    + " must be an HTML attribute name such as data-testid, but is '" + name + "'.");
        }
        return name;
    }

    // XPath predicate body matching the test id, e.g. @data-testid='contact__submit_btn'
    public static String xpathEquals(String testId) {
        return "@" + name() + "='" + testId + "'";
    }
}
