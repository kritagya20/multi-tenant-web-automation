package com.web.automation.portfolio_site_portfolio.ui.theme.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class ThemePage implements BasePage {

    // Desktop: the toggle at the end of the socials dock, shown once the visitor scrolls
    public final By socials__themeToggle_btn = new DynamicLocatorHelper("socials").button("themeToggle");
}
