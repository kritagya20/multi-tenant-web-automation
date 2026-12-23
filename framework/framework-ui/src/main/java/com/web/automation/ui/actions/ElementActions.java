package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import java.util.Arrays;

public class ElementActions {
    public static void clickElement(WebElement element, String... labelName) {

        WebDriver driver = DriverManager.getDriver();

        boolean shouldLog = labelName != null && labelName.length > 0;
        String label = shouldLog ? labelName[0] : "Element";

        int maxRetries = 3;
        int attempts = 0;

        while (attempts < maxRetries) {

            try {
                // Wait for visible + clickable
                FluentWaitConfig.getWait(5).until(ExpectedConditions.visibilityOf(element));
                FluentWaitConfig.getWait(5).until(ExpectedConditions.elementToBeClickable(element));

                try {
                    scrollToElement(element);
                } catch (Exception ignored) {}

                element.click();

                if (shouldLog) {
                    LoggerUtils.info(label + " clicked");
                }

                return;
            }

            // Retryable
            catch (StaleElementReferenceException ex) {

                attempts++;

                LoggerUtils.warn(
                        "Stale element detected for "
                                + label
                                + ". Retry "
                                + attempts
                                + "/"
                                + maxRetries
                );

                FluentWaitConfig.pause(1);
            }

            // Retryable
            catch (ElementClickInterceptedException ex) {

                LoggerUtils.warn(
                        "Click intercepted for "
                                + label
                                + ". Trying JS click."
                );

                clickByJS(element);
                return;
            }

            // Non-retryable
            catch (NoSuchElementException |
                   TimeoutException |
                   InvalidSelectorException ex) {

                LoggerUtils.error(
                        "Element not found: " + label,
                        ex
                );

                throw ex;
            }

            // Anything unexpected
            catch (Exception ex) {

                attempts++;

                LoggerUtils.warn(
                        "Unexpected click failure for "
                                + label
                                + ". Retry "
                                + attempts
                                + "/"
                                + maxRetries
                );

                if (attempts >= maxRetries) {

                    try {

                        new Actions(driver)
                                .moveToElement(element)
                                .click()
                                .perform();

                        return;

                    } catch (Exception actionEx) {

                        LoggerUtils.error(
                                "Click failed: " + label,
                                actionEx
                        );

                        throw actionEx;
                    }
                }
            }
        }
        // Every attempt hit a retryable error: fail here instead of returning as if the click happened
        throw new IllegalStateException("click failed after " + maxRetries + " attempts: " + label);
    }

    // ── By overload — use this for dynamic locators and navigation menus
    public static void clickElement(By locator, String... labelName) {
        WebDriver driver = DriverManager.getDriver();
        boolean shouldLog = labelName != null && labelName.length > 0;
        String label = shouldLog ? labelName[0] : "";
        int maxRetries = 3;
        int attempts = 0;
        while (attempts < maxRetries) {
            try {
                // visibilityOfElementLocated does a fresh findElement on every call
                // this is what makes stale retry actually work
                WebElement element = FluentWaitConfig.getWait()
                        .until(ExpectedConditions.visibilityOfElementLocated(locator));
                FluentWaitConfig.getWait()
                        .until(ExpectedConditions.elementToBeClickable(locator));
                try { scrollToElement(element); } catch (Exception ignored) {}
                element.click();
                if (shouldLog) LoggerUtils.info(label + " clicked");
                return;
            } catch (StaleElementReferenceException stale) {
                // Fresh findElement happens on next loop iteration via visibilityOfElementLocated
                if (shouldLog) LoggerUtils.warn("Stale element, retrying: " + label);
                else LoggerUtils.warn("Stale element detected, retrying");
                FluentWaitConfig.pause(1);
                attempts++;
            } catch (ElementClickInterceptedException interceptEx) {
                if (shouldLog) LoggerUtils.warn("Click intercepted for: " + label);
                else LoggerUtils.warn("Click intercepted, using JS fallback");
                // Re-find element fresh for JS click
                WebElement element = driver.findElement(locator);
                clickByJS(element);
                return;
            } catch (Exception ex) {
                if (shouldLog) LoggerUtils.error("Click failed on " + label + " | Reason: " + ex.getMessage(), ex);
                attempts++;
                if (attempts >= maxRetries) {
                    try {
                        WebElement element = driver.findElement(locator);
                        new Actions(driver).moveToElement(element).click().perform();
                        return;
                    } catch (Exception ignored) {}
                    throw ex;
                }
            }
        }
        // Every attempt hit a retryable error: fail here instead of returning as if the click happened
        throw new IllegalStateException("click failed after " + maxRetries + " attempts: " + label);
    }


    public static void clickIcon(WebElement elementXpath, String... iconName) {
        String label = (iconName.length > 0) ? iconName[0] + " icon" : "Icon";
        clickElement(elementXpath, label);
    }

    public static void clickIcon(By locator, String... iconName) {
        String label = (iconName != null && iconName.length > 0) ? iconName[0] + " icon" : "Icon";
        clickElement(locator, label);
    }


    public static void clickBtn(WebElement elementXpath, String... buttonName) {
        String label = (buttonName.length > 0) ? buttonName[0] + " button" : "Button";
        clickElement(elementXpath, label);
    }

    public static void clickBtn(By locator, String... buttonName) {
        String label = (buttonName != null && buttonName.length > 0) ? buttonName[0] + " button" : "Button";
        clickElement(locator, label);
    }


    public static void clickTab(WebElement elementXpath, String... tabName) {
        String label = (tabName.length > 0) ? tabName[0] + " tab" : "Tab";
        clickElement(elementXpath, label);
    }

    public static void clickTab(By locator, String... tabName) {
        String label = (tabName != null && tabName.length > 0) ? tabName[0] + " tab" : "Tab";
        clickElement(locator, label);
    }

    //method to select an option (radio button, checkbox etc) and log into the report
    public static void selectOption(WebElement elementXpath, String... optionName) {
        try {
            // Reuse base click method
            scrollToElement(elementXpath);
            if(optionName.length>0) {
                clickElement(elementXpath, optionName[0]);
            } else {
                clickElement(elementXpath);
            }
        } catch (RuntimeException e) {
            // A radio/checkbox/tab that cannot be selected fails the step (it used to be logged at debug level and ignored)
            throw new IllegalStateException("Failed to select option: " + Arrays.toString(optionName) + " | " + e.getMessage(), e);
        }
    }

    public static void clickByJS(WebElement element) {
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("arguments[0].click();", element);
    }

    public static void clickByJS(By locator, String... labelName) {
        WebDriver driver = DriverManager.getDriver();
        boolean shouldLog = labelName != null && labelName.length > 0;
        String label = shouldLog ? labelName[0] : "";
        WebElement element = FluentWaitConfig.getWait()
                .until(ExpectedConditions.presenceOfElementLocated(locator));
        clickByJS(element);
        if (shouldLog) LoggerUtils.info(label + " clicked via JS");
    }

    /**
     * Sets a switch or checkbox to on or off. The input is read first and clicked only when its state differs, since a
     * click flips it; the switches on the forms are hidden inputs behind a styled label, so the click goes through
     * JavaScript. Fails when a click is needed but the input is disabled, or when it does not reach the requested state
     * within 3 s.
     */
    public static void setSwitch(By locator, boolean on, String label) {
        WebElement input = FluentWaitConfig.getWait().until(ExpectedConditions.presenceOfElementLocated(locator));
        if (input.isSelected() != on) {
            if (!input.isEnabled()) {
                throw new IllegalStateException(label + " is disabled; it cannot be set " + (on ? "on" : "off") + ". Locator: " + locator);
            }
            clickByJS(input);
        }
        try {
            FluentWaitConfig.getWait(3, 250).until(driver ->
                    driver.findElement(locator).isSelected() == on ? Boolean.TRUE : null);
        } catch (TimeoutException notSet) {
            throw new IllegalStateException(label + " did not turn " + (on ? "on" : "off") + ". Locator: " + locator);
        }
        LoggerUtils.info(label + " set " + (on ? "on" : "off"));
    }

    //Hovers the mouse over the specified WebElement
    public static void hoverOverElement(WebElement element, String... elementName) {
        try {
            Actions actions = new Actions(DriverManager.getDriver());
            actions.moveToElement(element).build().perform();
            if(elementName.length > 0) {
                LoggerUtils.info("Hovered over element: " + elementName[0]);
            }
        } catch (Exception e) {
            LoggerUtils.error("Failed to hover over element");
        }
    }

    //scroll to element
    public static void scrollToElement( WebElement element) {
        WebDriver  driver = DriverManager.getDriver();
        try {
            if (driver instanceof JavascriptExecutor) {
                // Instant scroll (not 'smooth'): smooth scrolling is asynchronous and races the click that
                // follows, causing intermittent interactability errors. The behaviour is named because a page
                // with "scroll-behavior: smooth" in its CSS otherwise turns this call smooth too.
                ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
            }
        } catch (Exception e) {
            LoggerUtils.debugger("Error scrolling to element");
        }
    }

    // Scroll to the end of the page
    public static void scrollToBottom(){
        WebDriver driver = DriverManager.getDriver();
        try{
            if(driver instanceof JavascriptExecutor){
                ((JavascriptExecutor) driver).executeScript("window.scrollBy({top: document.body.scrollHeight, behavior: 'instant'})");
            }
        }catch (Exception e){
            LoggerUtils.debugger("Error scrolling to the end of the page");
        }
    }

}
