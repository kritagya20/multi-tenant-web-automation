package com.web.automation.ui.quality;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.config.ConfigLoader;
import com.web.automation.core.config.ConfigLocation;
import com.web.automation.core.config.source.ConfigSource;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public class ConsoleErrorsTest {

    private static final String FAVICON_404 =
            "10:00:00.000 http://localhost:4173/favicon.ico - Failed to load resource: the server responded with a status of 404 (Not Found)";
    private static final String UNCAUGHT = "10:00:01.000 Uncaught Error: boom";

    @Test
    public void readsEveryAllowedPatternWithItsDefectName() {
        Map<String, Pattern> allowed = ConsoleErrors.allowed(config(Map.of(
                ConsoleErrors.ALLOW_PREFIX + "faviconMissing", "/favicon\\.ico .*404",
                "framework.ui.testIdAttribute", "test-id")));
        Assert.assertEquals(allowed.keySet(), Set.of("faviconMissing"));
    }

    @Test
    public void keepsOnlyErrorsNoPatternAllows() {
        Map<String, Pattern> allowed = Map.of("faviconMissing", Pattern.compile("/favicon\\.ico .*404"));
        Assert.assertEquals(ConsoleErrors.unexpected(List.of(FAVICON_404, UNCAUGHT), allowed), List.of(UNCAUGHT));
    }

    @Test
    public void withoutAnAllowListEveryErrorIsUnexpected() {
        Assert.assertEquals(ConsoleErrors.unexpected(List.of(FAVICON_404), ConsoleErrors.allowed(config(Map.of()))),
                List.of(FAVICON_404));
    }

    @Test
    public void rejectsAPatternThatDoesNotCompile() {
        ConfigException error = Assert.expectThrows(ConfigException.class,
                () -> ConsoleErrors.allowed(config(Map.of(ConsoleErrors.ALLOW_PREFIX + "broken", "favicon(.ico"))));
        Assert.assertTrue(error.getMessage().contains(ConsoleErrors.ALLOW_PREFIX + "broken"), error.getMessage());
    }

    private static Config config(Map<String, String> keys) {
        ConfigLocation location = new ConfigLocation("acme", "shop", "test", "TAF_ACME_SHOP_TEST_");
        ConfigEnvironment environment = new ConfigEnvironment(ConsoleErrorsTest.class.getClassLoader(),
                name -> null, name -> null, Map::of);
        ConfigSource source = new ConfigSource() {
            @Override
            public String name() {
                return "test";
            }

            @Override
            public boolean required() {
                return true;
            }

            @Override
            public Optional<Map<String, String>> read() {
                return Optional.of(keys);
            }
        };
        return ConfigLoader.load(location, environment, List.of(source));
    }
}
