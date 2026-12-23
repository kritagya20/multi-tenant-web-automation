package com.web.automation.portfolio_site_portfolio.ui.about;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.helpers.Viewports;
import com.web.automation.portfolio_site_portfolio.ui.about.pages.AboutFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The About terminal. On a desktop it always shows its full output; on a phone it starts collapsed behind an expand
 * toggle (the site's breakpoint is 768 px).
 */
public class AboutTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.ABT_UI_001,
            description = "The terminal tabs switch between profile.json and architecture.sh",
            module = "About",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"about", "tabs"}
    )
    @Test
    public void terminalTabsSwitchOutput() {
        LoggerUtils.positiveFlow("About terminal tabs");

        AboutFlow aboutFlow = new AboutFlow();
        aboutFlow.openAboutSection();
        aboutFlow.verifyTerminalTabs();
    }

    @TestInfo(
            id = PortfolioTestIds.ABT_UI_002,
            description = "On a phone the terminal starts collapsed and expands from its toggle and the window's zoom button",
            module = "About",
            type = "Positive",
            severity = "Low",
            category = "Regression",
            tags = {"about", "toggle", "mobile"}
    )
    @Test
    public void terminalExpandsOnPhones() {
        LoggerUtils.positiveFlow("About terminal expand and collapse on a phone");

        Viewports.usePhone();
        AboutFlow aboutFlow = new AboutFlow();
        aboutFlow.openAboutSection();
        aboutFlow.verifyTerminalExpandToggle();
    }
}
