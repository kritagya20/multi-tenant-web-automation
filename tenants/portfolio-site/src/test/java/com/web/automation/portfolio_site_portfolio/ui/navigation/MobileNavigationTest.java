package com.web.automation.portfolio_site_portfolio.ui.navigation;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.helpers.Viewports;
import com.web.automation.portfolio_site_portfolio.ui.navigation.pages.NavigationFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * Navigation on a phone: a top bar with a theme button and a menu button that opens a drawer.
 */
public class MobileNavigationTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.NAV_UI_003,
            description = "On a phone the menu drawer lists every section, locks the page and closes again",
            module = "Navigation",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"navigation", "mobile", "drawer"}
    )
    @Test
    public void menuOpensAndCloses() {
        LoggerUtils.positiveFlow("Phone menu drawer");

        Viewports.usePhone();
        NavigationFlow navigationFlow = new NavigationFlow();
        navigationFlow.verifyPhoneLayout();
        navigationFlow.verifyMenuOpensAndCloses();
    }

    @TestInfo(
            id = PortfolioTestIds.NAV_UI_004,
            description = "Each menu link closes the drawer and brings its section to the top",
            module = "Navigation",
            type = "Positive",
            severity = "High",
            category = "Regression",
            tags = {"navigation", "mobile", "drawer"}
    )
    @Test
    public void menuLinksReachEverySection() {
        LoggerUtils.positiveFlow("Phone menu links");

        Viewports.usePhone();
        NavigationFlow navigationFlow = new NavigationFlow();
        for (PortfolioSection section : new PortfolioSection[]{PortfolioSection.CONTACT, PortfolioSection.ABOUT,
                PortfolioSection.PROJECTS, PortfolioSection.EXPERIENCE, PortfolioSection.HOME}) {
            navigationFlow.goToSectionFromMenu(section);
        }
    }

    @TestInfo(
            id = PortfolioTestIds.NAV_UI_005,
            description = "The menu's social icons match the socials dock, and both phone theme buttons change the theme",
            module = "Navigation",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"navigation", "mobile", "socials", "theme"}
    )
    @Test
    public void menuSocialsAndThemeButtons() {
        LoggerUtils.positiveFlow("Phone menu socials and theme buttons");

        Viewports.usePhone();
        NavigationFlow navigationFlow = new NavigationFlow();
        navigationFlow.verifyMenuSocialsMatchDock();
        navigationFlow.verifyPhoneThemeButtons();
    }
}
