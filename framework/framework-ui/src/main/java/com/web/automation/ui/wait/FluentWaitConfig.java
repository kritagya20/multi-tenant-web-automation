package com.web.automation.ui.wait;

import com.web.automation.utils.wait.Pause;

import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.ElementNotInteractableException;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.FluentWait;

import java.time.Duration;

public final class FluentWaitConfig {

    private static final long DEFAULT_TIMEOUT_SECONDS = 10;
    private static final long DEFAULT_POLLING_MILLIS = 500;

    private FluentWaitConfig() {
    }

    public static FluentWait<WebDriver> getWait() {
        return getWait(
                DEFAULT_TIMEOUT_SECONDS,
                DEFAULT_POLLING_MILLIS
        );
    }

    public static FluentWait<WebDriver> getWait(long timeoutSeconds) {
        return getWait(
                timeoutSeconds,
                DEFAULT_POLLING_MILLIS
        );
    }

    public static FluentWait<WebDriver> getWait(
            long timeoutSeconds,
            long pollingMillis
    ) {

        return new FluentWait<>(DriverManager.getDriver())
                .withTimeout(Duration.ofSeconds(timeoutSeconds))
                .pollingEvery(Duration.ofMillis(pollingMillis))
                .ignoring(NoSuchElementException.class)
                .ignoring(StaleElementReferenceException.class)
                .ignoring(ElementClickInterceptedException.class)
                .ignoring(ElementNotInteractableException.class);
    }

    public static FluentWait<WebDriver> shortWait() {
        return getWait(3, 250);
    }

    public static FluentWait<WebDriver> mediumWait() {
        return getWait(10, 500);
    }

    public static FluentWait<WebDriver> longWait() {
        return getWait(30, 1000);
    }

    public static void pause(long seconds) {
        Pause.seconds(seconds);
    }
}