package com.web.automation.droplink_web.ui.content.pages;

import com.web.automation.droplink_web.models.PageLink;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import java.util.List;
import java.util.Map;

public class ContentActions extends BaseActions<ContentPage> {

    public ContentActions() {
        super(ContentPage::new);
    }

    public void scrollToTop() {
        js().executeScript("window.scrollTo({ top: 0, behavior: 'instant' });");
    }

    public void clickMenu(String section) {
        ElementActions.clickBtn(page.menu__section_btn(section), "Menu button " + section);
    }

    // Whether the section's heading is on screen
    public boolean isHeadingInView(String section) {
        return Boolean.TRUE.equals(js().executeScript(
                "var r = arguments[0].getBoundingClientRect(); return r.top >= 0 && r.bottom <= window.innerHeight;",
                WaitFactory.waitFor(page.section__title_heading(section), WaitType.PRESENCE)));
    }

    // The page scrolls smoothly, so the heading arrives a moment after the click
    public boolean awaitHeadingInView(String section) {
        try {
            return FluentWaitConfig.getWait(5).until(driver -> isHeadingInView(section) ? Boolean.TRUE : null);
        } catch (TimeoutException e) {
            return false;
        }
    }

    public int countHomeSections() {
        return DriverManager.getDriver().findElements(page.home__more_section).size();
    }

    public void clickFooterQuestions() {
        ElementActions.clickBtn(page.footer__questions_btn, "Questions and privacy");
    }

    public String getAddress() {
        return BrowserActions.getCurrentPageURL();
    }

    public int countQuestions() {
        return cards().size();
    }

    public void clickQuestion(int index) {
        ElementActions.clickElement(cards().get(index).findElement(page.questions__item_btn), "Question " + (index + 1));
    }

    public boolean isAnswerShown(int index) {
        return cards().get(index).findElement(page.questions__answer_text).isDisplayed();
    }

    // Every link of the page
    @SuppressWarnings("unchecked")
    public List<PageLink> getLinks() {
        List<Map<String, Object>> links = (List<Map<String, Object>>) js().executeScript(
                "return Array.from(document.querySelectorAll('a[href]')).map(function (a) {"
                        + "  return { testId: a.dataset.testid || '', href: a.href, target: a.target, rel: a.rel }; });");
        return links.stream()
                .map(link -> new PageLink((String) link.get("testId"), (String) link.get("href"), (String) link.get("target"), (String) link.get("rel")))
                .toList();
    }

    // All text of the page, answers that are still closed included
    public String getAllText() {
        return (String) js().executeScript("return document.body.textContent;");
    }

    private List<WebElement> cards() {
        return WaitFactory.waitForElements(page.questions__item_card);
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
