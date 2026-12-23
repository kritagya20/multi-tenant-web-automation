package com.web.automation.portfolio_site_portfolio.ui.seo;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.seo.pages.SeoFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * How the site shows up in search results and in a shared link.
 *
 * <p>Two tests fail on real defects of the site and stay red until it is fixed:
 * <ul>
 *   <li>{@code sharePreviewHasAnImage}: there is no {@code og:image}, although {@code twitter:card} asks for a large
 *   image, so shared links show no picture.</li>
 *   <li>{@code pageDeclaresAnIcon}: there is no {@code <link rel="icon">}, so browsers ask for {@code /favicon.ico} at
 *   the server root, outside the site's base path, and get a 404 on every visit.</li>
 * </ul>
 */
public class SeoTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.SEO_UI_001,
            description = "Search results show the expected title and a real description",
            module = "SEO",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"seo", "metadata"}
    )
    @Test
    public void titleAndDescriptionAreSet() {
        TestData testData = TestDataProvider.fromFile("SeoTest.json");

        LoggerUtils.positiveFlow("Title and description");

        new SeoFlow().verifyTitleAndDescription(testData);
    }

    @TestInfo(
            id = PortfolioTestIds.SEO_UI_002,
            description = "The canonical link, the share URL and the sitemap (named in robots.txt) give one address",
            module = "SEO",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"seo", "metadata", "crawler"}
    )
    @Test
    public void oneCanonicalAddress() {
        LoggerUtils.positiveFlow("Canonical address");

        new SeoFlow().verifyOneCanonicalAddress();
    }

    @TestInfo(
            id = PortfolioTestIds.SEO_UI_003,
            description = "The structured data is valid and describes this page at its canonical address",
            module = "SEO",
            type = "Positive",
            severity = "Low",
            category = "Regression",
            tags = {"seo", "structured-data"}
    )
    @Test
    public void structuredDataDescribesThePage() {
        TestData testData = TestDataProvider.fromFile("SeoTest.json");

        LoggerUtils.positiveFlow("Structured data");

        new SeoFlow().verifyStructuredData(testData);
    }

    @TestInfo(
            id = PortfolioTestIds.SEO_UI_004,
            description = "A shared link shows a title, a description and an image",
            module = "SEO",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"seo", "social", "metadata"}
    )
    @Test
    public void sharePreviewHasAnImage() {
        LoggerUtils.positiveFlow("Share preview");

        new SeoFlow().verifySharePreview();
    }

    @TestInfo(
            id = PortfolioTestIds.SEO_UI_005,
            description = "The page declares a tab icon and the icon is served",
            module = "SEO",
            type = "Positive",
            severity = "Low",
            category = "Regression",
            tags = {"seo", "favicon"}
    )
    @Test
    public void pageDeclaresAnIcon() {
        LoggerUtils.positiveFlow("Tab icon");

        new SeoFlow().verifyFavicon();
    }
}
