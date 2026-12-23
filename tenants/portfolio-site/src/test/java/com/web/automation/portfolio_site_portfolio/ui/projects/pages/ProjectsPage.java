package com.web.automation.portfolio_site_portfolio.ui.projects.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import com.web.automation.ui.locator.TestIdAttribute;
import org.openqa.selenium.By;

public class ProjectsPage implements BasePage {

    private final DynamicLocatorHelper projects = new DynamicLocatorHelper("projects");

    public final By projects__carousel_container = projects.customElement("div", "carousel", "container");
    public final By projects__project_card = projects.customElement("div", "project", "card");
    public final By projects__prev_btn = projects.button("prev");
    public final By projects__next_btn = projects.button("next");
    public final By projects__counter_current = projects.customElement("span", "counter", "current");
    public final By projects__counter_total = projects.customElement("span", "counter", "total");
    public final By projects__code_link = projects.customElement("a", "code", "link");
    public final By projects__live_link = projects.customElement("a", "live", "link");
    public final By projects__githubCta_link = projects.customElement("a", "githubCta", "link");

    // Inside one project card: its code link and the badge of a project with no public links
    public final By projects__codeInCard_link = By.xpath(".//a[" + TestIdAttribute.xpathEquals("projects__code_link") + "]");
    public final By projects__liveInCard_link = By.xpath(".//a[" + TestIdAttribute.xpathEquals("projects__live_link") + "]");
    public final By projects__internalInCard_badge = By.xpath(".//*[" + TestIdAttribute.xpathEquals("projects__internal_badge") + "]");
    public final By projects__cardTitle_heading = By.cssSelector("article h3");

    // The project card the carousel shows in front
    public final By projects__activeProject_card = By.xpath("//div[" + TestIdAttribute.xpathEquals("projects__project_card")
            + " and contains(concat(' ', normalize-space(@class), ' '), ' active-frame ')]");

    public final By contact__name_input = new DynamicLocatorHelper("contact").input("name");
}
