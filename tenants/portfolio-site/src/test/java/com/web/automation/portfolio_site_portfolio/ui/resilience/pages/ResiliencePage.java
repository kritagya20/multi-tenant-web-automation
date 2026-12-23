package com.web.automation.portfolio_site_portfolio.ui.resilience.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class ResiliencePage implements BasePage {

    public final By hero__title_heading = new DynamicLocatorHelper("hero").customElement("h1", "title", "heading");
    public final By contact__message_form = new DynamicLocatorHelper("contact").customElement("form", "message", "form");
}
