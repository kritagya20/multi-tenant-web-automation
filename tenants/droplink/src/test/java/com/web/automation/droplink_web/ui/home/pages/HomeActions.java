package com.web.automation.droplink_web.ui.home.pages;

import com.web.automation.droplink_web.helpers.PageFiles;
import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.FileActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.JavascriptExecutor;

import java.nio.file.Path;

public class HomeActions extends ScreenActions<HomePage> {

    public HomeActions() {
        super(HomePage::new);
    }

    public String getTitle() {
        return WaitFactory.waitFor(page.home__title_heading, WaitType.VISIBLE).getText();
    }

    public String awaitTitle(String title) {
        return awaitText(page.home__title_heading, title);
    }

    public void chooseFile(Path file) {
        FileActions.uploadFile(WaitFactory.waitFor(page.file__pick_input, WaitType.PRESENCE), file.toString(), file.getFileName().toString());
    }

    public void chooseFileNamed(String name, int bytes) {
        PageFiles.choose(WaitFactory.waitFor(page.file__pick_input, WaitType.PRESENCE), name, bytes);
    }

    public String getProblem() {
        return WaitFactory.waitFor(page.home__problem_text, WaitType.VISIBLE).getText();
    }

    public boolean isProblemShown() {
        return !DriverManager.getDriver().findElements(page.home__problem_text).isEmpty();
    }

    public void clickInviteInstead() {
        ElementActions.clickBtn(page.home__create_btn, "Invite them instead");
    }

    // True when something is wider than the screen, so the page can be scrolled sideways
    public boolean isWiderThanScreen() {
        return Boolean.TRUE.equals(js().executeScript(
                "return document.documentElement.scrollWidth > document.documentElement.clientWidth;"));
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
