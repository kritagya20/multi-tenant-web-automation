package com.web.automation.droplink_web.ui.join.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.InputActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public class JoinActions extends BaseActions<JoinPage> {

    public JoinActions() {
        super(JoinPage::new);
    }

    // Opens the address as from a chat: the page loads from the start
    public void openInNewVisit(String url) {
        DriverManager.getDriver().get("about:blank");
        DriverManager.getDriver().get(url);
    }

    // Opens the address in the tab that already shows the page: only the part after the # changes, nothing reloads
    public void openInSameTab(String url) {
        DriverManager.getDriver().get(url);
    }

    public void reloadPage() {
        BrowserActions.refreshBrowser();
    }

    public String getAddress() {
        return BrowserActions.getCurrentPageURL();
    }

    public String getTitle() {
        return WaitFactory.waitFor(page.home__title_heading, WaitType.VISIBLE).getText();
    }

    public String getInviteCode() {
        return WaitFactory.waitFor(page.home__inviteCode_text, WaitType.VISIBLE).getText();
    }

    public String getDamagedLinkWarning() {
        return WaitFactory.waitFor(page.home__damagedLink_text, WaitType.VISIBLE).getText();
    }

    public boolean isDamagedLinkWarningShown() {
        return isShown(page.home__damagedLink_text);
    }

    public boolean isJoinInviteShown() {
        return isShown(page.home__joinInvite_btn);
    }

    public void clickJoinInvite() {
        ElementActions.clickBtn(page.home__joinInvite_btn, "Join");
    }

    // A real code or link: whoever knows it can ask to be let in, so it stays out of the log
    public void enterPrivately(String codeOrLink) {
        InputActions.enterSecret(page.home__code_input, "Code or link", codeOrLink);
    }

    public void clickNotNow() {
        ElementActions.clickBtn(page.home__forgetInvite_btn, "Not now");
    }

    public void enterCode(String code) {
        InputActions.enterData(page.home__code_input, "Code", code);
    }

    public void clickJoin() {
        ElementActions.clickBtn(page.home__join_btn, "Join");
    }

    public String getCodeError() {
        return WaitFactory.waitFor(page.home__codeError_text, WaitType.VISIBLE).getText();
    }

    public boolean isCodeMarkedInvalid() {
        return "true".equals(codeInput().getAttribute("aria-invalid"));
    }

    public boolean isCodeFocused() {
        return codeInput().equals(DriverManager.getDriver().switchTo().activeElement());
    }

    private WebElement codeInput() {
        return WaitFactory.waitFor(page.home__code_input, WaitType.VISIBLE);
    }

    private static boolean isShown(By locator) {
        return !DriverManager.getDriver().findElements(locator).isEmpty();
    }
}
