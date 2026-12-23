package com.web.automation.portfolio_site_portfolio.ui.hero;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.hero.pages.HeroFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

public class HeroTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.HRO_UI_001,
            description = "The hero shows the owner's name and finishes typing the role line",
            module = "Hero",
            type = "Positive",
            severity = "Critical",
            category = "Smoke",
            tags = {"hero", "content"}
    )
    @Test
    public void heroIntroducesOwner() {
        TestData testData = TestDataProvider.fromFile("HeroTest.json");

        LoggerUtils.positiveFlow("Hero introduction");

        new HeroFlow().verifyIntroduction(testData.getString("title"), testData.getString("typewriter"));
    }

    @TestInfo(
            id = PortfolioTestIds.HRO_UI_002,
            description = "Explore takes the visitor to the About section",
            module = "Hero",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"hero", "navigation"}
    )
    @Test
    public void exploreLeadsToAbout() {
        LoggerUtils.positiveFlow("Hero Explore button");

        new HeroFlow().exploreLeadsToAbout();
    }

    @TestInfo(
            id = PortfolioTestIds.HRO_UI_003,
            description = "The resume link opens the PDF in a new tab and the file is served",
            module = "Hero",
            type = "Positive",
            severity = "Critical",
            category = "Smoke",
            tags = {"hero", "resume", "links"}
    )
    @Test
    public void resumeLinkServesPdf() {
        LoggerUtils.positiveFlow("Hero resume link");

        new HeroFlow().verifyResumeLink();
    }

    @TestInfo(
            id = PortfolioTestIds.HRO_UI_004,
            description = "Clicking a skill tag opens the project that uses that skill",
            module = "Hero",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"hero", "projects"}
    )
    @Test
    public void skillTagOpensItsProject() {
        TestData testData = TestDataProvider.fromFile("HeroTest.json");

        LoggerUtils.positiveFlow("Hero skill tag opens a project");

        HeroFlow heroFlow = new HeroFlow();
        heroFlow.verifySatelliteCount(testData.getInt("skill_tag_count"));
        heroFlow.satelliteOpensProject(testData.getString("skill_tag"), testData.getString("project_number"));
    }
}
