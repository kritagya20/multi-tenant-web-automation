package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the visitor's device tells a page about its owner's wishes, emulated through DevTools (Chrome and Edge only).
 * It takes effect at once, also on a page that is already open, as when the owner changes the setting.
 */
public final class DevicePreferences {

    /** The device's light or dark setting, read by a page through {@code prefers-color-scheme}. */
    public enum ColorScheme { LIGHT, DARK }

    private DevicePreferences() {
    }

    public static void setColorScheme(ColorScheme scheme) {
        WebDriver driver = DriverManager.getDriver();
        if (!(driver instanceof ChromiumDriver chromium)) {
            throw new UnsupportedOperationException("Device preferences are supported on Chrome and Edge only.");
        }
        String value = scheme.name().toLowerCase(Locale.ROOT);
        chromium.executeCdpCommand("Emulation.setEmulatedMedia",
                Map.of("features", List.of(Map.of("name", "prefers-color-scheme", "value", value))));
        LoggerUtils.info("Device colour scheme set to " + value);
    }
}
