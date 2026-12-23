package com.web.automation.portfolio_site_portfolio.ui.experience.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import com.web.automation.ui.locator.TestIdAttribute;
import org.openqa.selenium.By;

public class ExperiencePage implements BasePage {

    private final DynamicLocatorHelper experience = new DynamicLocatorHelper("experience");

    public final By experience__timeline_card = experience.customElement("div", "timeline", "card");
    public final By experience__details_btn = experience.button("details");
    // The same button searched inside one card: an XPath starting with // would search the whole page from any element
    public final By experience__detailsInCard_btn = By.xpath(".//button[" + TestIdAttribute.xpathEquals("experience__details_btn") + "]");
    public final By experience__modal_overlay = experience.customElement("div", "modal", "overlay");
    public final By experience__dossier_modal = experience.customElement("div", "dossier", "modal");
    public final By experience__modal_heading = experience.customElement("h3", "modal", "heading");
    public final By experience__modalClose_btn = experience.button("modalClose");

    // Inside a timeline card and inside the modal heading: the role and the company. The card's desktop heading holds
    // the full company name on every screen size (hidden on phones, where the card shows an abbreviation).
    public final By experience__role_text = By.cssSelector(".tl-role");
    public final By experience__company_text = By.cssSelector(".tl-company");
    public final By experience__cardHeading_text = By.cssSelector(".tl-head-desktop .tl-title-heading");

    // Inside a timeline card, desktop layout: the highlights list and the skill tags
    public final By experience__highlight_item = By.cssSelector(".tl-bullets-desktop li");
    public final By experience__skill_tag = By.cssSelector(".tech-row .tech");
}
