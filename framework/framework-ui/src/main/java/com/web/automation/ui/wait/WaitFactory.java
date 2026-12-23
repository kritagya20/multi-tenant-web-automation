package com.web.automation.ui.wait;

import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.ElementNotInteractableException;

import java.util.List;

public class WaitFactory {

    /**
     * This method waits for an element to be clickable, visible, present, or invisible.
     * Performs diagnostic probing upon timeout to unwrap generic TimeoutException into exact root-cause exceptions
     * (NoSuchElementException, ElementNotInteractableException, ElementClickInterceptedException).
     *
     * @param locator The By locator for the element to wait for.
     * @param type The type of wait to perform.
     * @return The WebElement that was found.
     */
    public static WebElement waitFor(By locator, WaitType type) {
        try {
            var wait = FluentWaitConfig.getWait()
                    .withMessage("Wait [" + type + "] timed out for locator: " + locator);

            return switch (type) {
                case CLICKABLE -> wait.until(ExpectedConditions.elementToBeClickable(locator));
                case VISIBLE   -> wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
                case PRESENCE  -> wait.until(ExpectedConditions.presenceOfElementLocated(locator));
                case INVISIBLE -> {
                    wait.until(ExpectedConditions.invisibilityOfElementLocated(locator));
                    yield null;
                }
                case NONE -> DriverManager.getDriver().findElement(locator);
            };
        } catch (TimeoutException te) {
            diagnoseAndThrowWaitFailure(locator, type, te);
            throw te;
        }
    }

    public static WebElement waitFor(WebElement element, WaitType type) {
        try {
            var wait = FluentWaitConfig.getWait()
                    .withMessage("Wait [" + type + "] timed out for element: " + element);

            return switch (type) {
                case CLICKABLE -> wait.until(ExpectedConditions.elementToBeClickable(element));
                case VISIBLE   -> wait.until(ExpectedConditions.visibilityOf(element));
                case PRESENCE  -> wait.until(driver -> element.isDisplayed() ? element : null);
                case INVISIBLE -> {
                    wait.until(ExpectedConditions.invisibilityOf(element));
                    yield null;
                }
                case NONE -> element;
            };
        } catch (TimeoutException te) {
            diagnoseAndThrowElementFailure(element, type, te);
            throw te;
        }
    }

    public static List<WebElement> waitForElements(By locator) {
        try {
            return FluentWaitConfig.getWait()
                    .withMessage("Wait for elements list timed out for locator: " + locator)
                    .until(driver -> {
                        List<WebElement> elems = driver.findElements(locator);
                        return elems.isEmpty() ? null : elems;
                    });
        } catch (TimeoutException te) {
            diagnoseAndThrowWaitFailure(locator, WaitType.PRESENCE, te);
            throw te;
        }
    }

    public static <T> T waitForCondition(ExpectedCondition<T> condition) {
        return FluentWaitConfig.getWait().until(condition);
    }

    private static void diagnoseAndThrowWaitFailure(By locator, WaitType type, TimeoutException te) {
        try {
            var driver = DriverManager.getDriver();
            if (driver == null) return;

            List<WebElement> elements = driver.findElements(locator);
            if (elements.isEmpty()) {
                throw new NoSuchElementException(
                        "Wait [" + type + "] Failed — Element not found in DOM after timeout for locator: " + locator, te
                );
            }

            WebElement el = elements.get(0);
            if (!el.isDisplayed()) {
                throw new ElementNotInteractableException(
                        "Wait [" + type + "] Failed — Element exists in DOM but is NOT VISIBLE (display:none/hidden) for locator: " + locator, te
                );
            }

            if (type == WaitType.CLICKABLE && !el.isEnabled()) {
                throw new ElementNotInteractableException(
                        "Wait [" + type + "] Failed — Element is visible but DISABLED for locator: " + locator, te
                );
            }
        } catch (NoSuchElementException | ElementNotInteractableException rethrown) {
            throw rethrown;
        } catch (Exception ignored) {}
    }

    private static void diagnoseAndThrowElementFailure(WebElement element, WaitType type, TimeoutException te) {
        try {
            if (!element.isDisplayed()) {
                throw new ElementNotInteractableException(
                        "Wait [" + type + "] Failed — Element exists in DOM but is NOT VISIBLE for element: " + element, te
                );
            }
            if (type == WaitType.CLICKABLE && !element.isEnabled()) {
                throw new ElementNotInteractableException(
                        "Wait [" + type + "] Failed — Element is visible but DISABLED for element: " + element, te
                );
            }
        } catch (ElementNotInteractableException rethrown) {
            throw rethrown;
        } catch (Exception ignored) {}
    }
}
