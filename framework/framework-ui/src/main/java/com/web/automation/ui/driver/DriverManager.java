package com.web.automation.ui.driver;

import org.openqa.selenium.WebDriver;

/**
 * Thread‑local holder for WebDriver.
 * Each TestNG <test> block runs on its own thread, so every role gets
 * its own browser instance that is reused by all classes/methods in that thread.
 */
public final class DriverManager {

    private DriverManager() {}                // utility class – no instantiation

    /** One WebDriver per TestNG thread (parallel <test> blocks) */
    private static final ThreadLocal<WebDriver> TL_DRIVER = new ThreadLocal<>();

    /** Assign the driver for the current thread */
    public static void setDriver(WebDriver driver) {
        TL_DRIVER.set(driver);
    }

    /** Retrieve the driver for the current thread */
    public static WebDriver getDriver() {
        return TL_DRIVER.get();
    }

    /** Quit and clean up the driver for the current thread */
    public static void quitDriver() {
        WebDriver driver = TL_DRIVER.get();
        if (driver != null) {
            try {
                driver.quit();
                System.out.println("WebDriver quit for thread: " + Thread.currentThread().getName());
            } finally {
                TL_DRIVER.remove();           // avoid memory leaks
            }
        }
    }
}
