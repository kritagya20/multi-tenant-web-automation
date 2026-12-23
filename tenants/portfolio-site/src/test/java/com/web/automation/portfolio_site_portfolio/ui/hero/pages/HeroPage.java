package com.web.automation.portfolio_site_portfolio.ui.hero.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import com.web.automation.ui.locator.TestIdAttribute;
import org.openqa.selenium.By;

public class HeroPage implements BasePage {

    private final DynamicLocatorHelper hero = new DynamicLocatorHelper("hero");
    private final DynamicLocatorHelper projects = new DynamicLocatorHelper("projects");

    public final By hero__title_heading = hero.customElement("h1", "title", "heading");
    public final By hero__typewriter_badge = hero.customElement("div", "typewriter", "badge");
    public final By hero__explore_btn = hero.customElement("a", "explore", "btn");
    public final By hero__resume_link = hero.customElement("a", "resume", "link");
    public final By hero__satellite_node = hero.customElement("div", "satellite", "node");

    public final By projects__carousel_container = projects.customElement("div", "carousel", "container");
    public final By projects__counter_current = projects.customElement("span", "counter", "current");

    // The orbiting skill tag with the given label
    public By hero__satellite_node(String label) {
        return By.xpath("//div[" + TestIdAttribute.xpathEquals("hero__satellite_node") + " and normalize-space(.)='" + label + "']");
    }
}
