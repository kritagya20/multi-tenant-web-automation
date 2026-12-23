package com.web.automation.ui.browser;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Page viewport size for responsive checks. On Chrome and Edge the viewport is emulated through DevTools, so the page
 * sees exactly the requested width (a real window cannot shrink below the browser's minimum width, about 500 px when
 * headed). Other browsers get their window resized, which is the closest they offer.
 */
public final class BrowserViewport {

    private BrowserViewport() {
    }

    /**
     * Sets the page viewport to width x height CSS pixels. {@code mobile} also emulates a touch device (touch events,
     * the viewport meta tag, overlay scrollbars), which is what a phone layout check usually wants.
     */
    public static void set(int width, int height, boolean mobile) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Viewport size must be positive but is " + width + "x" + height + ".");
        }
        WebDriver driver = DriverManager.getDriver();
        if (driver instanceof ChromiumDriver chromium) {
            Map<String, Object> metrics = new HashMap<>();
            metrics.put("width", width);
            metrics.put("height", height);
            metrics.put("deviceScaleFactor", 0);
            metrics.put("mobile", mobile);
            chromium.executeCdpCommand("Emulation.setDeviceMetricsOverride", metrics);
            // Chrome rejects maxTouchPoints 0, so it is only sent when touch is turned on
            chromium.executeCdpCommand("Emulation.setTouchEmulationEnabled",
                    mobile ? Map.of("enabled", true, "maxTouchPoints", 5) : Map.of("enabled", false));
        } else {
            driver.manage().window().setSize(new Dimension(width, height));
            if (mobile) {
                LoggerUtils.warn("Touch emulation is available on Chrome and Edge only; resized the window instead.");
            }
        }
        LoggerUtils.info("Viewport set to " + width + "x" + height + (mobile ? " (mobile)" : ""));
    }

    // Removes the emulation and returns to the window's own viewport
    public static void reset() {
        WebDriver driver = DriverManager.getDriver();
        if (driver instanceof ChromiumDriver chromium) {
            chromium.executeCdpCommand("Emulation.clearDeviceMetricsOverride", new HashMap<>());
            chromium.executeCdpCommand("Emulation.setTouchEmulationEnabled", Map.of("enabled", false));
        }
        LoggerUtils.info("Viewport emulation cleared");
    }

    // The viewport size the page currently sees, as [innerWidth, innerHeight]
    public static int[] current() {
        Object size = ((JavascriptExecutor) DriverManager.getDriver())
                .executeScript("return [window.innerWidth, window.innerHeight];");
        List<?> values = (List<?>) size;
        return new int[]{((Number) values.get(0)).intValue(), ((Number) values.get(1)).intValue()};
    }
}
