package com.web.automation.portfolio_site_portfolio.ui.footer;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.footer.pages.FooterFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

import java.util.Map;

/**
 * The footer's visitor counter, fed by visitor-stats.json (rewritten by a daily job), and the socials dock.
 */
public class FooterTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.FTR_UI_001,
            description = "The visitor counter shows the count from the stats file, which is well formed",
            module = "Footer",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"footer", "visitor-stats"}
    )
    @Test
    public void visitorCountComesFromStatsFile() {
        LoggerUtils.positiveFlow("Visitor counter");

        FooterFlow footerFlow = new FooterFlow();
        Map<String, Object> stats = footerFlow.verifyStatsFile();
        footerFlow.openFooter();
        footerFlow.verifyVisitorCountShown(((Number) stats.get("totalViews")).longValue());
    }

    @TestInfo(
            id = PortfolioTestIds.FTR_UI_002,
            description = "The stats file was updated by the daily job within the allowed number of days",
            module = "Footer",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"footer", "visitor-stats", "freshness"}
    )
    @Test
    public void statsFileIsFresh() {
        TestData testData = TestDataProvider.fromFile("FooterTest.json");

        LoggerUtils.positiveFlow("Visitor stats freshness");

        FooterFlow footerFlow = new FooterFlow();
        footerFlow.verifyStatsFileFresh(footerFlow.verifyStatsFile(), testData.getInt("max_age_days"));
    }

    @TestInfo(
            id = PortfolioTestIds.FTR_UI_101,
            description = "When the stats file cannot be loaded the counter falls back to the count built into the page",
            module = "Footer",
            type = "Negative",
            severity = "Medium",
            category = "Regression",
            tags = {"footer", "visitor-stats", "resilience"}
    )
    @Test
    public void visitorCountFallsBackWhenStatsUnavailable() {
        LoggerUtils.negativeFlow("Visitor counter without the stats file");

        new FooterFlow().verifyFallbackCountWhenStatsBlocked();
    }

    @TestInfo(
            id = PortfolioTestIds.FTR_UI_003,
            description = "The socials dock links to each profile in a new tab and mails the same address as the contact section",
            module = "Footer",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"socials", "links"}
    )
    @Test
    public void socialLinksPointToProfiles() {
        TestData testData = TestDataProvider.fromFile("FooterTest.json");

        LoggerUtils.positiveFlow("Socials dock links");

        new FooterFlow().verifySocialLinks(testData);
    }
}
