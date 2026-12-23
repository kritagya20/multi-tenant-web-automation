package com.web.automation.portfolio_site_portfolio.ui.navigation;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.navigation.pages.NavigationFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * Desktop navigation: the floating header and its section links. The phone menu is covered by MobileLayoutTest.
 */
public class NavigationTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.NAV_UI_001,
            description = "The floating header is hidden on the hero and slides in once the visitor scrolls",
            module = "Navigation",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"navigation", "header", "scroll"}
    )
    @Test
    public void headerAppearsOnScroll() {
        LoggerUtils.positiveFlow("Header shown on scroll");

        new NavigationFlow().verifyHeaderAppearsOnScroll();
    }

    @TestInfo(
            id = PortfolioTestIds.NAV_UI_002,
            description = "Each navigation link scrolls to its section and becomes the active link",
            module = "Navigation",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"navigation", "header"}
    )
    @Test
    public void navLinksReachEverySection() {
        LoggerUtils.positiveFlow("Navigation links reach every section");

        NavigationFlow navigationFlow = new NavigationFlow();
        navigationFlow.verifyNavLinksInPageOrder();
        for (PortfolioSection section : PortfolioSection.values()) {
            navigationFlow.goToSectionAndVerify(section);
        }
    }
}
