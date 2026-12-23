package com.web.automation.portfolio_site_portfolio.ui.hero.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.ElementStateQueries;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.browser.BrowserFetch;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.TimeoutException;


public class HeroActions extends BaseActions<HeroPage> {

    public HeroActions() {
        super(HeroPage::new);
    }

    public String getTitle() {
        return ElementStateQueries.getText(page.hero__title_heading, "Hero title");
    }

    // The typewriter types its line after a ">" prompt once the hero card has landed; waits for the line to be complete
    public String awaitTypewriterText(String expected) {
        try {
            return FluentWaitConfig.getWait(10).until(driver -> {
                String text = typedLine();
                return text.equals(expected) ? text : null;
            });
        } catch (TimeoutException e) {
            return typedLine();
        }
    }

    private String typedLine() {
        String text = DriverManager.getDriver().findElement(page.hero__typewriter_badge).getText();
        return text.replaceFirst("^\\s*>\\s*", "").trim();
    }

    public void clickExplore() {
        ElementActions.clickElement(page.hero__explore_btn, "Explore");
    }

    public void clickSatellite(String label) {
        ElementActions.clickElement(page.hero__satellite_node(label), label + " skill tag");
    }

    public int getSatelliteCount() {
        return DriverManager.getDriver().findElements(page.hero__satellite_node).size();
    }

    public String getResumeHref() {
        return WaitFactory.waitFor(page.hero__resume_link, WaitType.PRESENCE).getAttribute("href");
    }

    public String getResumeTarget() {
        return WaitFactory.waitFor(page.hero__resume_link, WaitType.PRESENCE).getAttribute("target");
    }

    public String getCurrentUrl() {
        return BrowserActions.getCurrentPageURL();
    }

    public String getProjectCounter() {
        return WaitFactory.waitFor(page.projects__counter_current, WaitType.VISIBLE).getText().trim();
    }

    // Requests a file of the site from the page itself: status and content type, without downloading it
    public BrowserFetch.Response fetchFromPage(String url) {
        return BrowserFetch.status(url);
    }
}
