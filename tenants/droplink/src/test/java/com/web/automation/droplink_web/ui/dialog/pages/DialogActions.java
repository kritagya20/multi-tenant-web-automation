package com.web.automation.droplink_web.ui.dialog.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.Keys;
import org.openqa.selenium.interactions.Actions;

public class DialogActions extends ScreenActions<DialogPage> {

    // A point near the corner of the page, which no dialog covers
    private static final int OUTSIDE = 5;

    public DialogActions(String name) {
        super(() -> new DialogPage(name));
    }

    public String awaitTitle(String title) {
        return awaitText(page.title_heading, title);
    }

    // Whether the dialog got into that state in time
    public boolean awaitOpen(boolean open) {
        return awaitThat(() -> isOpen() == open);
    }

    public void clickClose() {
        ElementActions.clickBtn(page.close_btn, "Close");
    }

    public void pressEscape() {
        new Actions(DriverManager.getDriver()).sendKeys(Keys.ESCAPE).perform();
    }

    public void clickOutside() {
        new Actions(DriverManager.getDriver()).moveToLocation(OUTSIDE, OUTSIDE).click().perform();
    }

    private boolean isOpen() {
        return isPresent(page.window_modal) && DriverManager.getDriver().findElement(page.window_modal).isDisplayed();
    }
}
