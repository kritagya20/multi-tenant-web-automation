package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.util.Arrays;
import java.util.Objects;

public class ElementStateQueries {

    /**
     * True when the field cannot be typed into: it is disabled, or it carries a readonly attribute other than
     * readonly="false". Waits for the field to be present first.
     */
    public static boolean isReadOnly(By locator) {
        WebElement field = WaitFactory.waitFor(locator, WaitType.PRESENCE);
        String readonly = field.getAttribute("readonly");
        return !field.isEnabled() || (readonly != null && !readonly.equalsIgnoreCase("false"));
    }

    // Extracts text from an element and logs it.
    public static String getText(WebElement element, String... logPrefix) {
        try {
            WaitFactory.waitFor(element, WaitType.VISIBLE);
            String text = element.getText().trim();

            // If no visible text found, try to get 'value' attribute (for inputs)
            if (text.isEmpty()) {
                text = element.getAttribute("value");
            }

            // If still empty, check if any nested input has a value attribute (e.g. custom select wrapper)
            if ((text == null || text.trim().isEmpty()) && !element.findElements(By.tagName("input")).isEmpty()) {
                text = element.findElements(By.tagName("input")).get(0).getAttribute("value");
            }

            if (logPrefix.length > 0) {
                LoggerUtils.info(logPrefix[0] + ": " + text);
            }
            return text != null ? text.trim() : "";
        } catch (Exception e) {
            LoggerUtils.error("Error getting text from element: " + e.getMessage(), e);
            return "";
        }
    }

    public static String getText(By element, String... logPrefix){
        if(!Arrays.stream(logPrefix).toList().isEmpty()){
            return getText(DriverManager.getDriver().findElement(element),logPrefix);
        }
        return getText(DriverManager.getDriver().findElement(element));
    }


    // Extracts value attribute from an element and logs it.
    public static String getAttribute(WebElement element, String... logPrefix) {
        try {
            String text = Objects.requireNonNull(element.getAttribute("value")).trim();
            if (logPrefix.length > 0) {
                LoggerUtils.info(logPrefix[0] + ": " + text);
            }
            return text;
        } catch (Exception e) {
            LoggerUtils.error("Error getting attribute from element: " + e.getMessage(), e);
            return "";
        }
    }


    public static boolean isEnabled(WebElement element) {
        WebDriver driver = DriverManager.getDriver();

        try {
            // Wait until element is visible and clickable
            FluentWaitConfig.getWait(5).until(ExpectedConditions.visibilityOf(element));

            // Scroll into view to avoid interaction issues
            try {
                ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
            } catch (Exception ignored) {}

            return element.isEnabled();

        }catch (Exception e) {
            LoggerUtils.error("Error checking element enabled: " + e.getMessage(), e);
            return false;
        }
    }

    public static int getElementCount(WebElement element) {
        try {
            // Extract xpath from WebElement (PageFactory proxy)
            String elementStr = element.toString();

            String xpath = elementStr.substring(
                    elementStr.indexOf("-> xpath:") + 9,
                    elementStr.length() - 1
            ).trim();

            // Count all matching elements
            return DriverManager.getDriver().findElements(By.xpath(xpath)).size();

        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }
    public static int getElementCount(By locator) {
        try {
            return DriverManager.getDriver().findElements(locator).size();
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    // Overloaded method with default wait
    public static boolean isElementPresent(WebElement element) {
        return isElementPresent(element, 3);
    }

    // Overloaded method with default wait
    public static boolean isElementPresent(By element) {
        return isElementPresent(element, 3);
    }

    // Checks if an element is visible within the wait duration
    public static boolean isElementPresent(WebElement element, int waitSeconds, String... logMessage) {
        try {
            FluentWaitConfig.getWait(waitSeconds).until(ExpectedConditions.visibilityOf(element));

            if (logMessage.length > 0) {
                LoggerUtils.info("Element is present: " + logMessage[0]);
            }

            return element.isDisplayed();
        } catch (Exception e) {
            if (logMessage.length > 0) {
                LoggerUtils.error("Element not found: " + logMessage[0] + " | Reason: " + e.getMessage(),e);
            }
            return false;
        }
    }

    public static boolean isElementPresent(By element, int waitSeconds, String... logMessage) {
        try {
            FluentWaitConfig.getWait(waitSeconds).until(ExpectedConditions.presenceOfElementLocated(element));

            if (logMessage.length > 0) {
                LoggerUtils.info("Element is present: " + logMessage[0]);
            }

            return true;
        } catch (Exception e) {
            if (logMessage.length > 0) {
                LoggerUtils.error("Element not found: " + logMessage[0] + " | Reason: " + e.getMessage(),e);
            }
            return false;
        }
    }

}