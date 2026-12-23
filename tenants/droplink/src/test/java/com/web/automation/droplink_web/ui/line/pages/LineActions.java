package com.web.automation.droplink_web.ui.line.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.driver.DriverManager;

import java.util.List;

public class LineActions extends ScreenActions<LinePage> {

    public LineActions() {
        super(LinePage::new);
    }

    public String awaitTitle(String title) {
        return awaitText(page.paired__title_heading, title);
    }

    public String awaitLineStatus(String text) {
        return awaitText(page.paired__lineStatus_btn, text);
    }

    public void clickLineStatus() {
        ElementActions.clickBtn(page.paired__lineStatus_btn, "Line status");
    }

    // "" when the line needs no warning
    public String getWarning() {
        return textOf(page.paired__notChecked_text);
    }

    // The state of the picture on top of the page: calm, connected or trouble
    public boolean isPictureIn(String state) {
        String classes = DriverManager.getDriver().findElement(page.header__container_section).getAttribute("class");
        return List.of(classes.split(" ")).contains(state);
    }
}
