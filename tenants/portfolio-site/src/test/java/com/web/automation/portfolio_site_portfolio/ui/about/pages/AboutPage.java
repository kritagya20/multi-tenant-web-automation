package com.web.automation.portfolio_site_portfolio.ui.about.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class AboutPage implements BasePage {

    private final DynamicLocatorHelper about = new DynamicLocatorHelper("about");

    public final By about__terminal_window = about.customElement("div", "terminal", "window");
    public final By about__profile_tab = about.tab("profile");
    public final By about__architecture_tab = about.tab("architecture");
    public final By about__terminal_body = about.customElement("div", "terminal", "body");
    public final By about__terminalExpand_btn = about.button("terminalExpand");
    public final By about__terminalZoom_btn = about.button("terminalZoom");
}
