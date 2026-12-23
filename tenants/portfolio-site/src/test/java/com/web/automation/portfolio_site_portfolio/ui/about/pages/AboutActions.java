package com.web.automation.portfolio_site_portfolio.ui.about.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.By;

public class AboutActions extends BaseActions<AboutPage> {

    public AboutActions() {
        super(AboutPage::new);
    }

    // The terminal fades in once it is in view, so the scroll goes to the terminal itself, not the section top
    public void scrollToTerminal() {
        PageScroll.toSection(PortfolioSection.ABOUT);
        ElementActions.scrollToElement(WaitFactory.waitFor(page.about__terminal_window, WaitType.PRESENCE));
        WaitFactory.waitFor(page.about__terminal_window, WaitType.VISIBLE);
    }

    public void clickProfileTab() {
        ElementActions.clickTab(page.about__profile_tab, "profile.json");
    }

    public void clickArchitectureTab() {
        ElementActions.clickTab(page.about__architecture_tab, "architecture.sh");
    }

    public void clickExpandToggle() {
        ElementActions.clickBtn(page.about__terminalExpand_btn, "Expand terminal");
    }

    public void clickZoomButton() {
        ElementActions.clickBtn(page.about__terminalZoom_btn, "Terminal zoom");
    }

    public String getTerminalText() {
        return WaitFactory.waitFor(page.about__terminal_body, WaitType.VISIBLE).getText();
    }

    public boolean isTerminalExpanded() {
        return WaitFactory.waitFor(page.about__terminal_body, WaitType.PRESENCE).getAttribute("class").contains("expanded");
    }

    public String getExpandToggleState() {
        return WaitFactory.waitFor(page.about__terminalExpand_btn, WaitType.PRESENCE).getAttribute("aria-expanded");
    }

    public String getExpandToggleText() {
        return WaitFactory.waitFor(page.about__terminalExpand_btn, WaitType.VISIBLE).getText().trim();
    }

    public boolean isTabActive(By tab) {
        return WaitFactory.waitFor(tab, WaitType.PRESENCE).getAttribute("class").contains("active");
    }
}
