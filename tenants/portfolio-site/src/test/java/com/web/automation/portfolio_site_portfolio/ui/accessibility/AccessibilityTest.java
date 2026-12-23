package com.web.automation.portfolio_site_portfolio.ui.accessibility;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.JsonDataProvider;
import com.web.automation.data.provider.TestData;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.accessibility.pages.AccessibilityFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The automated WCAG 2.1 A and AA rules (axe-core) in each state a visitor sees. Violations of serious or critical
 * impact fail; lower ones are logged. Automated rules find part of the problems, never all; the keyboard tests are in
 * {@link KeyboardAccessibilityTest}.
 *
 * <p>The page is scanned only once it has stopped animating ({@code PageSettle}): sections fade in on scroll, and text
 * caught mid-fade fails contrast with colours nobody sees.</p>
 *
 * <p>All of them fail today on real defects of the site, found with axe-core 4.14 on 2026-12-22, and stay red until the
 * site is fixed (each failure lists the rule, the elements and axe's measurement):</p>
 * <ul>
 *   <li>{@code color-contrast} (solar theme): the string tokens of the About terminal's code view are slate
 *   {@code #64748b} on {@code #090d16}, 4.08:1 against the 4.5:1 required. Cosmic and starlight pass.</li>
 *   <li>{@code svg-img-alt}: the project links' and the phone menu's icon SVGs carry {@code role="img"} without a text
 *   alternative (the link already has a name; the icon should be {@code aria-hidden}).</li>
 *   <li>{@code label-content-name-mismatch}: the phone menu's theme button shows text that its accessible name leaves
 *   out, so voice control cannot use the words on screen.</li>
 *   <li>{@code scrollable-region-focusable}: the dossier's body scrolls but cannot be reached with the keyboard.</li>
 * </ul>
 */
public class AccessibilityTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.A11Y_UI_001,
            description = "The whole page, in each theme, has no serious accessibility violations",
            module = "Accessibility",
            type = "Positive",
            severity = "High",
            category = "Regression",
            tags = {"accessibility", "wcag", "theme"}
    )
    @Test(dataProvider = "jsonCases", dataProviderClass = JsonDataProvider.class)
    public void pageHasNoViolationsInEachTheme(TestData testData) {
        LoggerUtils.positiveFlow("Accessibility of the page in the " + testData.getString("theme") + " theme");

        new AccessibilityFlow().verifyWholePageInTheme(testData.getString("theme"));
    }

    @TestInfo(
            id = PortfolioTestIds.A11Y_UI_002,
            description = "The open phone menu has no serious accessibility violations",
            module = "Accessibility",
            type = "Positive",
            severity = "High",
            category = "Regression",
            tags = {"accessibility", "wcag", "mobile", "navigation"}
    )
    @Test
    public void phoneMenuHasNoViolations() {
        LoggerUtils.positiveFlow("Accessibility of the phone menu");

        new AccessibilityFlow().verifyPhoneMenu();
    }

    @TestInfo(
            id = PortfolioTestIds.A11Y_UI_003,
            description = "An open role dossier has no serious accessibility violations",
            module = "Accessibility",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"accessibility", "wcag", "mobile", "modal"}
    )
    @Test
    public void dossierHasNoViolations() {
        LoggerUtils.positiveFlow("Accessibility of a role dossier");

        new AccessibilityFlow().verifyDossier();
    }
}
