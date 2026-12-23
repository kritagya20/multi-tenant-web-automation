package com.web.automation.droplink_web.helpers;

import com.web.automation.core.context.RunContextHolder;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;

import java.util.function.Supplier;

/**
 * Actions on a screen that changes by itself, because the other device or the server did something. Reading a text means
 * waiting until it is the expected one; the flow then checks what was read.
 */
public abstract class ScreenActions<P extends BasePage> extends BaseActions<P> {

    private static final long POLLING_MILLIS = 100;

    protected ScreenActions(Supplier<P> page) {
        super(page);
    }

    // The text once it is the expected one, or whatever is there when the time is up ("" when there is no such element)
    protected String awaitText(By locator, String expected) {
        awaitThat(() -> expected.equals(textOf(locator)));
        return textOf(locator);
    }

    // Whether the condition came true in time
    protected boolean awaitThat(Supplier<Boolean> condition) {
        int seconds = RunContextHolder.current().config().requireInt("droplink.screenTimeoutSeconds");
        try {
            return FluentWaitConfig.getWait(seconds, POLLING_MILLIS).until(driver -> condition.get());
        } catch (TimeoutException e) {
            return false;
        }
    }

    protected boolean isPresent(By locator) {
        return !DriverManager.getDriver().findElements(locator).isEmpty();
    }

    // "" while the screen has no such element
    protected String textOf(By locator) {
        try {
            return DriverManager.getDriver().findElement(locator).getText();
        } catch (NoSuchElementException | StaleElementReferenceException e) {
            return "";
        }
    }
}
