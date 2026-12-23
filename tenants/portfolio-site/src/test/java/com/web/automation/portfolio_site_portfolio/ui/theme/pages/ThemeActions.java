package com.web.automation.portfolio_site_portfolio.ui.theme.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.JavascriptExecutor;

public class ThemeActions extends BaseActions<ThemePage> {

    // Where the site keeps the visitor's choice
    private static final String THEME_STORAGE_KEY = "kritagya-portfolio-theme";

    public ThemeActions() {
        super(ThemePage::new);
    }

    public void clickThemeToggle() {
        ElementActions.clickBtn(page.socials__themeToggle_btn, "Theme toggle");
    }

    public String getThemeToggleLabel() {
        return WaitFactory.waitFor(page.socials__themeToggle_btn, WaitType.PRESENCE).getAttribute("aria-label");
    }

    // The theme the page applies: the data-theme attribute of <html>
    public String getAppliedTheme() {
        return (String) js().executeScript("return document.documentElement.getAttribute('data-theme');");
    }

    public String getStoredTheme() {
        return (String) js().executeScript("return window.localStorage.getItem(arguments[0]);", THEME_STORAGE_KEY);
    }

    public void reloadPage() {
        BrowserActions.refreshBrowser();
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
