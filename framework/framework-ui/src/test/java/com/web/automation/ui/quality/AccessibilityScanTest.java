package com.web.automation.ui.quality;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.config.ConfigLoader;
import com.web.automation.core.config.ConfigLocation;
import com.web.automation.core.config.source.ConfigSource;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class AccessibilityScanTest {

    private static final AccessibilityScan.Finding CONTRAST =
            new AccessibilityScan.Finding("color-contrast", "serious", "contrast", "url", List.of("#a"), null);
    private static final AccessibilityScan.Finding REGION =
            new AccessibilityScan.Finding("region", "moderate", "landmarks", "url", List.of("#b"), null);
    private static final AccessibilityScan.Finding NAME =
            new AccessibilityScan.Finding("button-name", "critical", "name", "url", List.of("#c"), null);

    @Test
    public void failsAtAndAboveTheConfiguredImpactOnly() {
        Assert.assertEquals(AccessibilityScan.failing(List.of(CONTRAST, REGION, NAME), "serious", Map.of()), List.of(CONTRAST, NAME));
        Assert.assertEquals(AccessibilityScan.failing(List.of(CONTRAST, REGION, NAME), "minor", Map.of()), List.of(CONTRAST, REGION, NAME));
    }

    @Test
    public void anAllowedRuleDoesNotFail() {
        Assert.assertEquals(AccessibilityScan.failing(List.of(CONTRAST, NAME), "serious", Map.of("color-contrast", "defect")), List.of(NAME));
    }

    @Test
    public void readsTagsAndThresholdFromConfig() {
        Config config = config(Map.of(AccessibilityScan.TAGS_KEY, "wcag2a, wcag2aa ,", AccessibilityScan.FAIL_ON_KEY, " Serious "));
        Assert.assertEquals(AccessibilityScan.tags(config), List.of("wcag2a", "wcag2aa"));
        Assert.assertEquals(AccessibilityScan.failOn(config), "serious");
    }

    @Test
    public void rejectsAnUnknownThreshold() {
        Config config = config(Map.of(AccessibilityScan.FAIL_ON_KEY, "severe"));
        ConfigException error = Assert.expectThrows(ConfigException.class, () -> AccessibilityScan.failOn(config));
        Assert.assertTrue(error.getMessage().contains(AccessibilityScan.FAIL_ON_KEY), error.getMessage());
    }

    @Test
    public void anAllowedRuleMustNameItsDefect() {
        Map<String, String> keys = new HashMap<>();
        keys.put(AccessibilityScan.ALLOW_PREFIX + "color-contrast", " ");
        Assert.expectThrows(ConfigException.class, () -> AccessibilityScan.allowed(config(keys)));
        Assert.assertEquals(AccessibilityScan.allowed(config(Map.of(AccessibilityScan.ALLOW_PREFIX + "region", "no landmarks"))),
                Map.of("region", "no landmarks"));
    }

    @Test
    public void describesAFindingWithItsFirstDetail() {
        AccessibilityScan.Finding finding = new AccessibilityScan.Finding("color-contrast", "serious", "contrast", "url",
                List.of("#a", "#b"), "ratio  1.47\n of 4.5");
        Assert.assertEquals(finding.describe(), "[serious] color-contrast: contrast (2 elements: #a, #b) url"
                + System.lineSeparator() + "    first: ratio 1.47 of 4.5");
    }

    private static Config config(Map<String, String> keys) {
        ConfigLocation location = new ConfigLocation("acme", "shop", "test", "TAF_ACME_SHOP_TEST_");
        ConfigEnvironment environment = new ConfigEnvironment(AccessibilityScanTest.class.getClassLoader(),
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
