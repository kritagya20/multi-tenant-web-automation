package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import com.web.automation.ui.locator.ToastLocators;
import java.util.List;
import com.web.automation.utils.Verify;


public class MessageAssertions {

    private MessageAssertions() {

    }

    public static void verifyErrorMsg(String errorMsg) {
        try {

            String safeText = errorMsg.toLowerCase();

            By errorLocator = By.xpath(
                    "//*[@class='error-message' and contains(" +
                            "translate(normalize-space(.), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), '"
                            + safeText + "')]"
            );
            WebElement errorElement = FluentWaitConfig.getWait(10)
                    .until(driver -> {
                        try {
                            WebElement el = driver.findElement(errorLocator);
                            return el.isDisplayed() ? el : null;
                        } catch (Exception e) {
                            return null;
                        }
                    });

            String actualMsg = ElementStateQueries.getText(errorElement);
            LoggerUtils.info("Error Message Displayed: " + actualMsg);


        } catch (TimeoutException e) {
            LoggerUtils.error("Error Message Not Displayed: " + errorMsg, e);
        } catch (Exception e) {
            LoggerUtils.error("Exception while verifying error message: " + errorMsg, e);
        }
    }

    // Used to remove extra white spaces and underscores
    public static String normalizeText(String str){
        if(str == null){
            return null;
        }

        return str.replaceAll("[ _]+","").toLowerCase();
    }

    // Used to compare two data are same or note irrespective of Spaces and Underscores
    public static boolean verifyNormalizeData(String actualData,String expectedData){
        return (normalizeText(actualData).equals(normalizeText(expectedData)));
    }


    /**
     * Verifies toast message using the generic toast container XPath and close button.
     *
     * @param toastMsg Expected toast message substring
     */
    public static void verifyToastMsg(String toastMsg) {
        verifyToastMsg(toastMsg, ToastLocators.GENERIC_TOAST, ToastLocators.DEFAULT_CLOSE_BTN);
    }

    /**
     * Verifies toast message using a custom toast container XPath or formatted XPath pattern.
     *
     * @param param1 Expected toast message or custom XPath
     * @param param2 Custom XPath or expected toast message (order-independent)
     */
    public static void verifyToastMsg(String param1, String param2) {
        if (param1 == null && param2 == null) {
            throw new AssertionError("Toast verification called without an expected message. Pass the expected text; a missing value would hide a missing check.");
        }

        String toastMsg = param1;
        String customToastXpath = param2;

        // Auto-detect argument order if caller provided (customToastXpath, toastMsg)
        if (param1 != null && (param1.startsWith("//") || param1.startsWith("(") || param1.startsWith("./"))
                && param2 != null && !param2.startsWith("//") && !param2.startsWith("(") && !param2.startsWith("./")) {
            customToastXpath = param1;
            toastMsg = param2;
        }

        verifyToastMsg(toastMsg, customToastXpath, ToastLocators.DEFAULT_CLOSE_BTN);
    }

    /**
     * Verifies toast message with custom toast XPath and custom close button XPath.
     *
     * @param toastMsg Expected toast message substring
     * @param customToastXpath Custom container XPath or formatted XPath template
     * @param customCloseBtnXpath Custom close button XPath
     */
    public static void verifyToastMsg(String toastMsg, String customToastXpath, String customCloseBtnXpath) {
        if (toastMsg == null || toastMsg.trim().isEmpty()) {
            throw new AssertionError("Toast verification called with a null or empty expected message. A missing value (for example a misspelled test-data key) must not turn the check off.");
        }

        String safeText = toastMsg.toLowerCase().trim();
        By toastLocator = buildToastLocator(customToastXpath, safeText);

        try {
            // First check presence within reasonable wait
            if (!ElementStateQueries.isElementPresent(toastLocator, 3)) {
                // If text-specific match failed, check if the toast container is visible to give immediate diagnostic feedback
                String containerXpath = (customToastXpath != null && !customToastXpath.contains("%s") && !customToastXpath.contains("translate("))
                        ? customToastXpath : ToastLocators.GENERIC_TOAST;
                try {
                    By containerBy = By.xpath(containerXpath);
                    if (ElementStateQueries.isElementPresent(containerBy, 1)) {
                        WebElement containerEl = DriverManager.getDriver().findElement(containerBy);
                        String actualText = ElementStateQueries.getText(containerEl);
                        closeToast(containerEl, customCloseBtnXpath);
                        throw new AssertionError("Toast text did not match. Expected: [" + toastMsg + "] Actual: [" + actualText + "]");
                    }
                } catch (Exception ignored) {}

                throw new AssertionError("Toast message was expected but not found. Expected: [" + toastMsg + "] using XPath: " + customToastXpath);
            }

            WebElement toast = FluentWaitConfig.getWait(5)
                    .until(driver -> {
                        try {
                            WebElement element = driver.findElement(toastLocator);
                            return element.isDisplayed() ? element : null;
                        } catch (Exception ignored) {
                            return null;
                        }
                    });

            if (toast == null) {
                throw new AssertionError("Toast message disappeared before validation. Expected: " + toastMsg);
            }

            String actualMsg = ElementStateQueries.getText(toast);
            LoggerUtils.info("Toast Message Displayed. Expected: [" + toastMsg + "] Actual: [" + actualMsg + "]");

            closeToast(toast, customCloseBtnXpath);

        } catch (TimeoutException e) {
            throw new AssertionError("Toast message not displayed within timeout. Expected: " + toastMsg, e);
        } catch (Exception e) {
            throw new AssertionError("Unable to verify toast message. Expected: " + toastMsg + ". Reason: " + e.getMessage(), e);
        }
    }

    /**
     * Verifies toast message using a Selenium By locator.
     *
     * @param toastMsg Expected toast message substring
     * @param customToastLocator Custom By locator for the toast element
     */
    public static void verifyToastMsg(String toastMsg, By customToastLocator) {
        verifyToastMsg(toastMsg, customToastLocator, By.xpath(ToastLocators.DEFAULT_CLOSE_BTN));
    }

    /**
     * Verifies toast message using Selenium By locators for both toast and close button.
     *
     * @param toastMsg Expected toast message substring
     * @param customToastLocator Custom By locator for the toast element
     * @param customCloseBtnLocator Custom By locator for the close button
     */
    public static void verifyToastMsg(String toastMsg, By customToastLocator, By customCloseBtnLocator) {
        if (customToastLocator == null) {
            verifyToastMsg(toastMsg);
            return;
        }

        try {
            if (!ElementStateQueries.isElementPresent(customToastLocator, 3)) {
                throw new AssertionError("Toast was expected but not found. Expected: [" + toastMsg + "] Locator: " + customToastLocator);
            }

            WebElement toast = FluentWaitConfig.getWait(5)
                    .until(driver -> {
                        try {
                            WebElement element = driver.findElement(customToastLocator);
                            return element.isDisplayed() ? element : null;
                        } catch (Exception ignored) {
                            return null;
                        }
                    });

            if (toast == null) {
                throw new AssertionError("Toast message disappeared before validation. Expected: " + toastMsg);
            }

            String actualMsg = ElementStateQueries.getText(toast);
            LoggerUtils.info("Toast Message Displayed. Expected: [" + toastMsg + "] Actual: [" + actualMsg + "]");
            // This locator does not carry the expected text, so the text is compared here (same rule as the XPath variant: contains, ignoring case)
            boolean matches = actualMsg != null && actualMsg.toLowerCase().contains(toastMsg.toLowerCase().trim());
            closeToastByLocator(toast, customCloseBtnLocator);
            if (!matches) {
                throw new AssertionError("Toast text did not match. Expected: [" + toastMsg + "] Actual: [" + actualMsg + "]");
            }

        } catch (TimeoutException e) {
            throw new AssertionError("Toast message not displayed within timeout. Expected: " + toastMsg, e);
        } catch (Exception e) {
            throw new AssertionError("Unable to verify toast message. Expected: " + toastMsg + ". Reason: " + e.getMessage(), e);
        }
    }

    /**
     * Builds XPath By locator from custom XPath string and expected message.
     */
    private static By buildToastLocator(String customToastXpath, String safeText) {
        String textPredicate = "contains(translate(normalize-space(.), " +
                "'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), '" + safeText + "')";

        if (customToastXpath == null || customToastXpath.trim().isEmpty()) {
            return By.xpath("//div[@id='hide-toaster' and " + textPredicate + "]");
        }

        String trimmed = customToastXpath.trim();

        // If custom xpath contains format placeholder %s
        if (trimmed.contains("%s")) {
            return By.xpath(String.format(trimmed, safeText));
        }

        // If custom xpath already contains text checking logic
        if (trimmed.toLowerCase().contains(safeText) || trimmed.contains("translate(")) {
            return By.xpath(trimmed);
        }

        // If container xpath passed, wrap and append text condition
        return By.xpath("(" + trimmed + ")[" + textPredicate + "]");
    }

    /**
     * Closes the toast using internal close button or global fallback.
     */
    private static void closeToast(WebElement toastElement, String customCloseBtnXpath) {
        try {
            // 1. Try finding close button scoped inside the toast element
            if (toastElement != null) {
                try {
                    List<WebElement> scopedBtns = toastElement.findElements(
                            By.xpath(".//button[contains(@class, 'close') or contains(@class, 'btn-close') or @aria-label='btn-close' or @data-bs-dismiss='alert']")
                    );
                    if (!scopedBtns.isEmpty() && scopedBtns.get(0).isDisplayed()) {
                        ElementActions.clickElement(scopedBtns.get(0));
                        return;
                    }
                } catch (Exception ignored) {}
            }

            // 2. Global close button fallback
            By closeButton = (customCloseBtnXpath != null && !customCloseBtnXpath.trim().isEmpty())
                    ? By.xpath(customCloseBtnXpath)
                    : By.xpath(ToastLocators.DEFAULT_CLOSE_BTN);

            if (ElementStateQueries.isElementPresent(closeButton, 1)) {
                WaitFactory.waitFor(closeButton, WaitType.CLICKABLE);
                ElementActions.clickElement(DriverManager.getDriver().findElement(closeButton));
            }
        } catch (Exception ignored) {}
    }

    /**
     * Closes the toast using custom By locator.
     */
    private static void closeToastByLocator(WebElement toastElement, By customCloseBtnLocator) {
        try {
            if (toastElement != null) {
                try {
                    List<WebElement> scopedBtns = toastElement.findElements(
                            By.xpath(".//button[contains(@class, 'close') or contains(@class, 'btn-close') or @aria-label='btn-close' or @data-bs-dismiss='alert']")
                    );
                    if (!scopedBtns.isEmpty() && scopedBtns.get(0).isDisplayed()) {
                        ElementActions.clickElement(scopedBtns.get(0));
                        return;
                    }
                } catch (Exception ignored) {}
            }

            if (customCloseBtnLocator != null && ElementStateQueries.isElementPresent(customCloseBtnLocator, 1)) {
                WaitFactory.waitFor(customCloseBtnLocator, WaitType.CLICKABLE);
                ElementActions.clickElement(DriverManager.getDriver().findElement(customCloseBtnLocator));
            }
        } catch (Exception ignored) {}
    }
}
