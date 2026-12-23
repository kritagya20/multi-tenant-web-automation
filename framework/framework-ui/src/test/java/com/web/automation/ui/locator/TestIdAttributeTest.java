package com.web.automation.ui.locator;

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

public class TestIdAttributeTest {

    @Test
    public void readsTheConfiguredAttribute() {
        Assert.assertEquals(TestIdAttribute.from(configWith("test-id")), "test-id");
    }

    @Test
    public void trimsSurroundingWhitespace() {
        Assert.assertEquals(TestIdAttribute.from(configWith("  data-qa ")), "data-qa");
    }

    @Test
    public void rejectsAValueThatWouldBreakTheSelector() {
        ConfigException error = Assert.expectThrows(ConfigException.class,
                () -> TestIdAttribute.from(configWith("data-testid'] | //*[@x")));
        Assert.assertTrue(error.getMessage().contains(TestIdAttribute.KEY), error.getMessage());
    }

    @Test
    public void failsWhenTheKeyIsMissing() {
        Assert.expectThrows(RuntimeException.class, () -> TestIdAttribute.from(config(Map.of())));
    }

    private static Config configWith(String attribute) {
        return config(Map.of(TestIdAttribute.KEY, attribute));
    }

    private static Config config(Map<String, String> keys) {
        ConfigLocation location = new ConfigLocation("acme", "shop", "test", "TAF_ACME_SHOP_TEST_");
        ConfigEnvironment environment = new ConfigEnvironment(TestIdAttributeTest.class.getClassLoader(),
                name -> null, name -> null, Map::of);
        return ConfigLoader.load(location, environment, List.of(source(keys)));
    }

    private static ConfigSource source(Map<String, String> keys) {
        return new ConfigSource() {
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
    }
}
