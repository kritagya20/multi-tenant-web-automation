package com.web.automation.portfolio_site_portfolio.ui.footer.pages;

import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.browser.BrowserFetch;
import com.web.automation.ui.browser.BrowserNetwork;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import java.util.List;

public class FooterActions extends BaseActions<FooterPage> {

    // The stats file the footer reads, relative to the site's base URL
    public static final String STATS_FILE = "visitor-stats.json";

    public FooterActions() {
        super(FooterPage::new);
    }

    public void scrollToFooter() {
        ElementActions.scrollToElement(WaitFactory.waitFor(page.footer__container_footer, WaitType.PRESENCE));
    }

    // The count text once it is no longer the "..." placeholder shown while the stats load
    public String awaitVisitorCountText() {
        try {
            return FluentWaitConfig.getWait(10).until(driver -> {
                String text = driver.findElement(page.footer__visitor_count).getText().trim();
                return text.matches(".*\\d.*") ? text : null;
            });
        } catch (TimeoutException e) {
            return DriverManager.getDriver().findElement(page.footer__visitor_count).getText().trim();
        }
    }

    // The stats file as the site serves it next to the page (the query string keeps the service worker out of it)
    public BrowserFetch.Response fetchStatsFile() {
        return BrowserFetch.get(STATS_FILE + "?cb=" + System.currentTimeMillis());
    }

    // Makes the stats file unreachable and reloads, as if the file or the network failed
    public void blockStatsFileAndReload() {
        BrowserNetwork.blockUrls("*" + STATS_FILE + "*");
        BrowserActions.refreshBrowser();
        PageScroll.toTop();
    }

    public List<WebElement> getDockLinks() {
        return WaitFactory.waitForElements(page.socials__dock_link);
    }

    public String getContactEmailHref() {
        return WaitFactory.waitFor(page.contact__email_link, WaitType.PRESENCE).getAttribute("href");
    }
}
