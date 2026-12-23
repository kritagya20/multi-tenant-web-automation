package com.web.automation.portfolio_site_portfolio.ui.navigation.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import com.web.automation.ui.locator.TestIdAttribute;
import org.openqa.selenium.By;

public class NavigationPage implements BasePage {

    private final DynamicLocatorHelper navbar = new DynamicLocatorHelper("navbar");

    public final By navbar__main_header = navbar.customElement("header", "main", "header");
    public final By navbar__nav_link = navbar.customElement("a", "nav", "link");
    public final By navbar__activeNav_link = By.xpath("//a[" + TestIdAttribute.xpathEquals("navbar__nav_link")
            + " and contains(concat(' ', normalize-space(@class), ' '), ' active ')]");

    // Phone layout: the top bar, its menu drawer and the drawer's links and buttons
    public final By navbar__hamburger_btn = navbar.button("hamburger");
    public final By navbar__mobileTheme_btn = navbar.button("mobileTheme");
    public final By navbar__menu_drawer = navbar.customElement("div", "menu", "drawer");
    public final By navbar__drawerClose_btn = navbar.button("drawerClose");
    public final By navbar__drawer_link = navbar.customElement("a", "drawer", "link");
    public final By navbar__drawerSocial_link = navbar.customElement("a", "drawerSocial", "link");
    public final By navbar__drawerTheme_btn = navbar.button("drawerTheme");

    public final By socials__dock_link = new DynamicLocatorHelper("socials").customElement("a", "dock", "link");

    // The drawer link with the given label
    public By navbar__drawer_link(String label) {
        return By.xpath("//a[" + TestIdAttribute.xpathEquals("navbar__drawer_link") + " and normalize-space(.)='" + label + "']");
    }

    // The desktop navigation link with the given label
    public By navbar__nav_link(String label) {
        return By.xpath("//a[" + TestIdAttribute.xpathEquals("navbar__nav_link") + " and normalize-space(.)='" + label + "']");
    }
}
