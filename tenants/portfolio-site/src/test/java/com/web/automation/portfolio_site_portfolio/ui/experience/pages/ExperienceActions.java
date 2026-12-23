package com.web.automation.portfolio_site_portfolio.ui.experience.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;

import java.util.List;

public class ExperienceActions extends BaseActions<ExperiencePage> {

    public ExperienceActions() {
        super(ExperiencePage::new);
    }

    public void scrollToExperience() {
        PageScroll.toSection(PortfolioSection.EXPERIENCE);
    }

    public int getCardCount() {
        return WaitFactory.waitForElements(page.experience__timeline_card).size();
    }

    // "Role · Company" from the card's desktop heading (read from the DOM, so it works while the heading is hidden)
    public String getCardHeading(int index) {
        WebElement card = card(index);
        ElementActions.scrollToElement(card);
        // Cards slide in once scrolled into view
        WaitFactory.waitFor(card, WaitType.VISIBLE);
        WebElement heading = card.findElement(page.experience__cardHeading_text);
        return textOf(heading.findElement(page.experience__role_text)) + " · "
                + textOf(heading.findElement(page.experience__company_text));
    }

    public int getVisibleHighlightCount(int index) {
        return (int) card(index).findElements(page.experience__highlight_item).stream().filter(WebElement::isDisplayed).count();
    }

    public int getVisibleSkillTagCount(int index) {
        return (int) card(index).findElements(page.experience__skill_tag).stream().filter(WebElement::isDisplayed).count();
    }

    public boolean isDetailsButtonShown(int index) {
        List<WebElement> buttons = card(index).findElements(page.experience__detailsInCard_btn);
        return !buttons.isEmpty() && buttons.get(0).isDisplayed();
    }

    public void clickDetails(int index) {
        WebElement button = card(index).findElement(page.experience__detailsInCard_btn);
        ElementActions.clickElement(button, "Details of card " + (index + 1));
    }

    public String getModalHeading() {
        WebElement heading = WaitFactory.waitFor(page.experience__modal_heading, WaitType.VISIBLE);
        return heading.findElement(page.experience__role_text).getText().trim() + " · "
                + heading.findElement(page.experience__company_text).getText().trim();
    }

    public void clickModalClose() {
        ElementActions.clickBtn(page.experience__modalClose_btn, "Close dossier");
    }

    public void pressEscape() {
        new Actions(DriverManager.getDriver()).sendKeys(Keys.ESCAPE).perform();
    }

    // Clicks the dimmed backdrop beside the dossier (its top-left corner), not the dossier itself
    public void clickOverlayOutsideModal() {
        WebElement overlay = WaitFactory.waitFor(page.experience__modal_overlay, WaitType.VISIBLE);
        int offsetX = -overlay.getSize().getWidth() / 2 + 20;
        int offsetY = -overlay.getSize().getHeight() / 2 + 20;
        new Actions(DriverManager.getDriver()).moveToElement(overlay, offsetX, offsetY).click().perform();
    }

    public boolean awaitModalOpen() {
        return WaitFactory.waitFor(page.experience__dossier_modal, WaitType.VISIBLE).isDisplayed();
    }

    // The dossier leaves with an exit animation; true once it is gone from the page
    public boolean awaitModalClosed() {
        try {
            return FluentWaitConfig.getWait(5).until(driver ->
                    driver.findElements(page.experience__dossier_modal).isEmpty() ? Boolean.TRUE : null);
        } catch (TimeoutException e) {
            return false;
        }
    }

    // The page behind an open dossier must not scroll: the site sets overflow hidden on <html> and <body> while it is open
    public boolean isPageScrollLocked() {
        Object locked = ((org.openqa.selenium.JavascriptExecutor) DriverManager.getDriver()).executeScript(
                "return document.documentElement.style.overflow === 'hidden' && document.body.style.overflow === 'hidden';");
        return Boolean.TRUE.equals(locked);
    }

    private static String textOf(WebElement element) {
        return element.getAttribute("textContent").trim();
    }

    private WebElement card(int index) {
        List<WebElement> cards = WaitFactory.waitForElements(page.experience__timeline_card);
        return cards.get(index);
    }
}
