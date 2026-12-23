package com.web.automation.droplink_web.ui.content.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** What there is to read below the first screen. */
public class ContentPage implements BasePage {

    private final DynamicLocatorHelper questions = new DynamicLocatorHelper("questions");

    public final By questions__item_card = questions.customElement("details", "item", "card");
    // Relative to one item card
    public final By questions__item_btn = By.xpath(".//summary");
    public final By questions__answer_text = By.xpath(".//p");

    public final By home__more_section = By.cssSelector("[data-testid='how__container_section'], [data-testid='questions__container_section'], [data-testid='maker__container_section']");
    public final By footer__questions_btn = new DynamicLocatorHelper("footer").button("questions");

    // The menu button of a section: how, questions or maker
    public By menu__section_btn(String section) {
        return new DynamicLocatorHelper("menu").button(section);
    }

    public By section__title_heading(String section) {
        return new DynamicLocatorHelper(section).customElement("h2", "title", "heading");
    }
}
