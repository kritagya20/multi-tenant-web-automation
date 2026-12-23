package com.web.automation.ui.actions;

import com.web.automation.core.config.LogMasking;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;


public class InputActions {

    public static void enterData(By locator, String fieldName, String data) {
        WebElement element = FluentWaitConfig.getWait(5)
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
        enterData(element, fieldName, data);
    }

    //enter data and log into the report (1. click on input field, 2. clear existing value, 3. enter new value)
    // As enterData, for text that must not reach a log or report although its field is an ordinary one
    public static void enterSecret(By locator, String fieldName, String secret) {
        enterData(locator, null, secret); // without a field name nothing is logged
        LoggerUtils.info(fieldName + " entered (value not shown)");
    }

    public static void enterData(WebElement element, String fieldName, String data) {

        String label = fieldName != null ? fieldName : "Field";

        int maxRetries = 2;
        int attempts = 0;

        while (attempts < maxRetries) {

            try {

                // Wait for visible + clickable
                FluentWaitConfig.getWait(5).until(ExpectedConditions.visibilityOf(element));
                FluentWaitConfig.getWait(5).until(ExpectedConditions.elementToBeClickable(element));

                // Instant (non-smooth) scroll so the element is positioned BEFORE we interact with it.
                // Smooth scrolling is asynchronous and races the subsequent click, causing intermittent
                // interactability/state errors.
                if (DriverManager.getDriver() instanceof JavascriptExecutor) {
                    ((JavascriptExecutor) DriverManager.getDriver())
                            .executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
                }

                element.click();

                // Safe clear: element.clear() throws InvalidElementStateException on many React/custom inputs
                // (readonly-toggled, masked, or searchable-select inputs), which previously forced a full
                // 2s retry on nearly every field. Select-all + delete clears without throwing.
                clearViaKeys(element);

                element.sendKeys(data);

                if(fieldName != null){
                    LoggerUtils.info(label + " entered: " + loggedValue(element, label, data));
                }
                return;
            }

            // Retryable exceptions
            catch (StaleElementReferenceException | InvalidElementStateException ex) {

                attempts++;
                LoggerUtils.warn("Unable to enter data in " + label + ". Retry " + attempts + "/" + maxRetries);
                FluentWaitConfig.pause(1);
            }

            // Non-retryable
            catch (NoSuchElementException | InvalidSelectorException ex) {
                LoggerUtils.error("Field not found: " + label, ex);
                throw ex;
            }

            catch (Exception ex) {
                attempts++;

                LoggerUtils.warn("Unexpected failure while entering data in " + label + ". Retry " + attempts + "/" + maxRetries);

                if (attempts >= maxRetries) {

                    try {
                        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();

                        js.executeScript("arguments[0].focus();", element);
                        js.executeScript("arguments[0].value='';", element);
                        js.executeScript( "arguments[0].value=arguments[1];", element, data);

                        LoggerUtils.info(label + " entered using JS fallback" );
                        return;

                    } catch (Exception jsEx) {
                        LoggerUtils.error("Failed to enter data in " + label, jsEx);
                        throw jsEx;
                    }
                }
            }
        }
        // Every attempt hit a retryable error: fail here instead of returning as if the data entry happened
        throw new IllegalStateException("data entry failed after " + maxRetries + " attempts: " + label);
    }

    // Clears an input without using element.clear() (which throws on readonly/masked/React inputs).
    private static void clearViaKeys(WebElement element) {
        try {
            String existing = element.getAttribute("value");
            if (existing != null && !existing.isEmpty()) {
                element.sendKeys(Keys.chord(Keys.CONTROL, "a"));
                element.sendKeys(Keys.DELETE);
            }
        } catch (Exception ignored) {
            // Non-fatal: if the field cannot be key-cleared, sendKeys of new data below still proceeds.
        }
    }

    public static void enterDataCharWise(By locator, String fieldName, String data) {
        WebElement element = FluentWaitConfig.getWait(5)
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
        enterDataCharWise(element, fieldName, data);
    }

    public static void enterDataCharWise(By locator, String data) {
        enterDataCharWise(locator, null, data);
    }

    public static void enterDataCharWise(WebElement elementXpath, String data) {
        enterDataCharWise(elementXpath,null,data);
    }

    // Enters data character by character with delay between each keystroke
    public static void enterDataCharWise(WebElement element, String fieldName, String data) {
        String label = fieldName != null ? fieldName : "Field";

        int maxRetries = 2;
        int attempts = 0;
        long delayInMillis = 20;

        while (attempts < maxRetries) {

            try {

                // Wait for visible + clickable
                FluentWaitConfig.getWait(5).until(ExpectedConditions.visibilityOf(element));

                FluentWaitConfig.getWait(5).until(ExpectedConditions.elementToBeClickable(element));

                // Scroll to center
                if (DriverManager.getDriver() instanceof JavascriptExecutor js) {

                    js.executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
                }

                element.click();
                element.clear();
                element.sendKeys(Keys.chord(Keys.CONTROL, "a"));
                element.sendKeys(Keys.BACK_SPACE);

                // Character-by-character typing
                for (char ch : data.toCharArray()) {

                    element.sendKeys(String.valueOf(ch));

                    try {
                        Thread.sleep(delayInMillis);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("Typing interrupted", ex);
                    }
                }

                if(fieldName != null){
                    LoggerUtils.info(label + " entered: " + loggedValue(element, label, data));
                }
                return;
            }

            // Retryable
            catch (StaleElementReferenceException | InvalidElementStateException ex) {

                attempts++;

                LoggerUtils.warn("Unable to enter char-wise data in "+ label + ". Retry "+ attempts+ "/"+ maxRetries);

                FluentWaitConfig.pause(1);
            }

            // Non-retryable
            catch (NoSuchElementException | InvalidSelectorException ex) {

                LoggerUtils.error("Field not found: " + label, ex );
                throw ex;
            }

            // Everything else
            catch (Exception ex) {

                attempts++;

                LoggerUtils.warn("Unexpected failure while entering char-wise data in "+ label+ ". Retry "+ attempts+ "/"+ maxRetries);

                if (attempts >= maxRetries) {

                    try {
                        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();

                        js.executeScript("arguments[0].focus();", element);
                        js.executeScript("arguments[0].value='';", element);
                        js.executeScript("arguments[0].value=arguments[1];", element,data);

                        LoggerUtils.info(label + " entered using JS fallback");
                        return;

                    } catch (Exception jsEx) {
                        LoggerUtils.error("Failed to enter char-wise data in " + label,jsEx);
                        throw jsEx;
                    }
                }
            }
        }
        // Every attempt hit a retryable error: fail here instead of returning as if the data entry happened
        throw new IllegalStateException("data entry failed after " + maxRetries + " attempts: " + label);
    }

    //method overload to enter data without logging it in to reports
    public static void enterData(WebElement element, String data) {
        enterData(element,null,data);
    }

    // clearInputField to clear the field
    public static void clearInputField(String inputFieldName, WebElement... elements) {
        try {

            for (WebElement element : elements) {
                // Reuse enterData with empty string to clear the field
                element.sendKeys("");
                if( !ElementStateQueries.getText(element).isEmpty()) {
                    clearInputFieldUsingJS(element);
                };
            }
            if(inputFieldName != null) {
                LoggerUtils.info("Cleared input field(s): " + inputFieldName);
            }
        } catch (Exception e) {

            if(inputFieldName != null){
                LoggerUtils.error("Failed to clear input field for " + inputFieldName + " : " + e.getMessage(), e);
                return;
            }
            LoggerUtils.error("Failed to clear input field(s) : " + e.getMessage(), e);
        }
    }

    //method overload to clear data from input fields without logging it in to reports
    public static void clearInputField(WebElement... elements) {
        clearInputField(null, elements);
    }

    public static void clearInputField(By locator) {
        WebElement element = FluentWaitConfig.getWait(5)
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
        clearInputField((String) null, element);
    }

    public static void clearInputField(String inputFieldName, By locator) {
        WebElement element = FluentWaitConfig.getWait(5)
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
        clearInputField(inputFieldName, element);
    }

    public static void clearInputFieldUsingJS( WebElement... elements) {
        WebDriver driver = DriverManager.getDriver();
        JavascriptExecutor js = (JavascriptExecutor) driver;

        try {
            for (WebElement element : elements) {
                // Scroll element into view and focus
                js.executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", element);
                js.executeScript("arguments[0].focus();", element);
                Thread.sleep(150);

                // Try normal clear method
                element.click();
                element.sendKeys(Keys.chord(Keys.CONTROL, "a"));
                element.sendKeys(Keys.DELETE);
                Thread.sleep(150);

                // Check if value remains (React/Angular inputs)
                String before = element.getAttribute("value");
                if (before != null && !before.isEmpty()) {
                    js.executeScript(
                            "arguments[0].value='';" +
                                    "arguments[0].dispatchEvent(new Event('input', { bubbles: true }));" +
                                    "arguments[0].dispatchEvent(new Event('change', { bubbles: true }));" +
                                    "arguments[0].dispatchEvent(new Event('blur', { bubbles: true }));",
                            element
                    );
                    Thread.sleep(150);
                }

                // Verify cleared
                String after = element.getAttribute("value");
                if (after != null && !after.isEmpty()) {
                    LoggerUtils.info("Field not cleared properly via standard method, JS fallback applied");
                    js.executeScript("arguments[0].value='';", element);
                }

            }

        } catch (Exception e) {
            LoggerUtils.error("Failed to clear input field " + e.getMessage());
            Assert.fail("Failed to clear input field(s)");
        }
    }

    // The value as it may appear in logs and reports: secrets (password inputs, or a field named like a password, PIN or
    // OTP) have their last characters masked (LogMasking), the rest is printed as it is
    static String loggedValue(WebElement element, String label, String data) {
        if (data == null) {
            return "null";
        }
        boolean secretField = label != null && label.toLowerCase().matches(".*(password|passcode|pass key|passkey|\\bpin\\b|otp).*");
        if (!secretField && element != null) {
            try {
                secretField = "password".equalsIgnoreCase(element.getAttribute("type"));
            } catch (WebDriverException ignored) {
                // the element is gone; the label decides
            }
        }
        return secretField ? LogMasking.mask(data) : data;
    }}
