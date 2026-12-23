package com.web.automation.portfolio_site_portfolio.ui.accessibility.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class AccessibilityPage implements BasePage {

    private final DynamicLocatorHelper experience = new DynamicLocatorHelper("experience");
    private final DynamicLocatorHelper navbar = new DynamicLocatorHelper("navbar");

    // Phone layout: the button on a role card that opens its dossier, and the dossier
    public final By experience__details_btn = experience.button("details");
    public final By experience__dossier_modal = experience.customElement("div", "dossier", "modal");

    // Phone layout: the menu drawer
    public final By navbar__menu_drawer = navbar.customElement("div", "menu", "drawer");
}
