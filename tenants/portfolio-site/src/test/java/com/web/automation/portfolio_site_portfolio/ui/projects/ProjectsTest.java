package com.web.automation.portfolio_site_portfolio.ui.projects;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.projects.pages.ProjectsFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The project carousel: one card in front, a counter, previous and next buttons, and the arrow keys.
 */
public class ProjectsTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.PRJ_UI_001,
            description = "Next and Previous step through every project and stop at both ends",
            module = "Projects",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"projects", "carousel"}
    )
    @Test
    public void carouselStepsThroughEveryProject() {
        LoggerUtils.positiveFlow("Project carousel buttons");

        ProjectsFlow projectsFlow = new ProjectsFlow();
        projectsFlow.openProjectsSection();
        projectsFlow.verifyCarouselStepsThroughEveryProject();
    }

    @TestInfo(
            id = PortfolioTestIds.PRJ_UI_002,
            description = "The arrow keys move the carousel, but not while the visitor types in a form field",
            module = "Projects",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"projects", "carousel", "keyboard"}
    )
    @Test
    public void arrowKeysMoveCarousel() {
        LoggerUtils.positiveFlow("Project carousel keyboard");

        ProjectsFlow projectsFlow = new ProjectsFlow();
        projectsFlow.openProjectsSection();
        projectsFlow.verifyArrowKeysMoveCarousel();
        projectsFlow.verifyArrowKeysIgnoredWhileTyping();
    }

    @TestInfo(
            id = PortfolioTestIds.PRJ_UI_003,
            description = "Every project links to its repository or is marked internal, and links open safely in a new tab",
            module = "Projects",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"projects", "links"}
    )
    @Test
    public void projectLinksPointToRepositories() {
        TestData testData = TestDataProvider.fromFile("ProjectsTest.json");

        LoggerUtils.positiveFlow("Project links");

        ProjectsFlow projectsFlow = new ProjectsFlow();
        projectsFlow.openProjectsSection();
        projectsFlow.verifyProjectLinks(testData.getString("repository_prefix"), testData.getString("profile_url"));
    }
}
