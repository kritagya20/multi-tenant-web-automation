package com.web.automation.portfolio_site_portfolio.ui.experience;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.helpers.Viewports;
import com.web.automation.portfolio_site_portfolio.ui.experience.pages.ExperienceFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The experience timeline, one card per role. A desktop shows each role's highlights inline; a phone shows a short
 * summary and opens the highlights in a dossier modal. Role and company names are read from the cards, not from test
 * data, so the tests do not change when the content does.
 */
public class ExperienceTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.EXP_UI_001,
            description = "On a desktop every role card shows its role, company, highlights and skills",
            module = "Experience",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"experience", "content"}
    )
    @Test
    public void everyRoleShowsItsHighlights() {
        TestData testData = TestDataProvider.fromFile("ExperienceTest.json");

        LoggerUtils.positiveFlow("Experience timeline on a desktop");

        ExperienceFlow experienceFlow = new ExperienceFlow();
        experienceFlow.openExperienceSection();
        experienceFlow.verifyCardCount(testData.getInt("role_count"));
        experienceFlow.verifyEveryRoleShowsHighlights();
    }

    @TestInfo(
            id = PortfolioTestIds.EXP_UI_002,
            description = "On a phone every role card opens a dossier about that role, which its close button dismisses",
            module = "Experience",
            type = "Positive",
            severity = "High",
            category = "Regression",
            tags = {"experience", "modal", "mobile"}
    )
    @Test
    public void everyCardOpensItsDossierOnPhones() {
        TestData testData = TestDataProvider.fromFile("ExperienceTest.json");

        LoggerUtils.positiveFlow("Experience dossiers on a phone");

        Viewports.usePhone();
        ExperienceFlow experienceFlow = new ExperienceFlow();
        experienceFlow.openExperienceSection();
        experienceFlow.verifyCardCount(testData.getInt("role_count"));
        experienceFlow.verifyEveryCardOpensItsDossier();
    }

    @TestInfo(
            id = PortfolioTestIds.EXP_UI_003,
            description = "Escape and a tap beside the dossier both close it",
            module = "Experience",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"experience", "modal", "keyboard", "mobile"}
    )
    @Test
    public void dossierClosesWithEscapeAndBackdrop() {
        LoggerUtils.positiveFlow("Experience dossier dismissal on a phone");

        Viewports.usePhone();
        ExperienceFlow experienceFlow = new ExperienceFlow();
        experienceFlow.openExperienceSection();
        experienceFlow.verifyEscapeClosesDossier();
        experienceFlow.verifyBackdropClosesDossier();
    }
}
