package com.web.automation.portfolio_site_portfolio.ui.projects.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.InputActions;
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

public class ProjectsActions extends BaseActions<ProjectsPage> {

    public ProjectsActions() {
        super(ProjectsPage::new);
    }

    public void scrollToProjects() {
        PageScroll.toSection(PortfolioSection.PROJECTS);
        ElementActions.scrollToElement(WaitFactory.waitFor(page.projects__carousel_container, WaitType.PRESENCE));
    }

    public void clickNext() {
        ElementActions.clickBtn(page.projects__next_btn, "Next project");
    }

    public void clickPrevious() {
        ElementActions.clickBtn(page.projects__prev_btn, "Previous project");
    }

    // Arrow keys go to the page, not to a field
    public void pressArrow(Keys arrow) {
        new Actions(DriverManager.getDriver()).sendKeys(arrow).perform();
    }

    // Focuses the contact name field and presses an arrow key there. The form fades in once in view, so it is
    // scrolled to first.
    public void pressArrowInContactField(Keys arrow) {
        PageScroll.toSection(PortfolioSection.CONTACT);
        InputActions.enterData(page.contact__name_input, "Name", "Visitor");
        WaitFactory.waitFor(page.contact__name_input, WaitType.VISIBLE).sendKeys(arrow);
    }

    public String getCounter() {
        return WaitFactory.waitFor(page.projects__counter_current, WaitType.PRESENCE).getText().trim();
    }

    // Waits for the counter to show the expected number, returning what it shows
    public String awaitCounter(String expected) {
        try {
            return FluentWaitConfig.getWait(3).until(driver -> expected.equals(getCounter()) ? expected : null);
        } catch (TimeoutException e) {
            return getCounter();
        }
    }

    public String getTotal() {
        return WaitFactory.waitFor(page.projects__counter_total, WaitType.PRESENCE).getText().trim();
    }

    public int getCardCount() {
        return WaitFactory.waitForElements(page.projects__project_card).size();
    }

    // 1-based position of the card in front, 0 when none is marked
    public int getActiveCardNumber() {
        List<WebElement> cards = DriverManager.getDriver().findElements(page.projects__project_card);
        List<WebElement> active = DriverManager.getDriver().findElements(page.projects__activeProject_card);
        return active.isEmpty() ? 0 : cards.indexOf(active.get(0)) + 1;
    }

    public boolean isPreviousEnabled() {
        return WaitFactory.waitFor(page.projects__prev_btn, WaitType.PRESENCE).isEnabled();
    }

    public boolean isNextEnabled() {
        return WaitFactory.waitFor(page.projects__next_btn, WaitType.PRESENCE).isEnabled();
    }

    public List<WebElement> getCards() {
        return DriverManager.getDriver().findElements(page.projects__project_card);
    }

    public String getCardTitle(WebElement card) {
        return card.findElement(page.projects__cardTitle_heading).getAttribute("textContent").trim();
    }

    public List<WebElement> getCodeLinks(WebElement card) {
        return card.findElements(page.projects__codeInCard_link);
    }

    public List<WebElement> getLiveLinks(WebElement card) {
        return card.findElements(page.projects__liveInCard_link);
    }

    public boolean hasInternalBadge(WebElement card) {
        return !card.findElements(page.projects__internalInCard_badge).isEmpty();
    }

    public WebElement getGithubCta() {
        return WaitFactory.waitFor(page.projects__githubCta_link, WaitType.PRESENCE);
    }
}
