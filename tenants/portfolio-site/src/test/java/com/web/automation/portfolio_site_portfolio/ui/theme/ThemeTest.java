package com.web.automation.portfolio_site_portfolio.ui.theme;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.theme.pages.ThemeFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The site has three colour themes. Every test starts in a new browser profile, so the first visit is always the
 * default theme.
 */
public class ThemeTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.THM_UI_001,
            description = "A first visit gets the Solar theme, and the toggle cycles Solar, Cosmic, Starlight and back",
            module = "Theme",
            type = "Positive",
            severity = "Medium",
            category = "Smoke",
            tags = {"theme", "socials"}
    )
    @Test
    public void toggleCyclesThroughThemes() {
        LoggerUtils.positiveFlow("Theme toggle cycle");

        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.revealThemeToggle();
        themeFlow.verifyToggleCyclesThroughThemes();
    }

    @TestInfo(
            id = PortfolioTestIds.THM_UI_002,
            description = "The chosen theme is still applied after a reload",
            module = "Theme",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"theme", "localStorage"}
    )
    @Test
    public void chosenThemeSurvivesReload() {
        LoggerUtils.positiveFlow("Theme kept across a reload");

        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.revealThemeToggle();
        themeFlow.switchToTheme("starlight");
        themeFlow.reloadPage();
        themeFlow.revealThemeToggle();
        themeFlow.verifyTheme("starlight", "Starlight");
    }
}
