package com.web.automation.portfolio_site_portfolio.ui.accessibility;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.accessibility.pages.AccessibilityFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The role dossier (phone layout, also on a narrow or zoomed desktop window) for keyboard and screen-reader users,
 * which the automated rules cannot judge: axe does not know a plain {@code div} is meant to be a dialog.
 *
 * <p>Both tests fail on real defects of the site and stay red until it is fixed: the dossier is a plain {@code div}
 * with no {@code role="dialog"}, {@code aria-modal} or name, and opening it leaves keyboard focus on the page behind
 * it, so Tab moves through content the visitor cannot see.</p>
 */
public class KeyboardAccessibilityTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.A11Y_UI_004,
            description = "Opening a dossier with the keyboard moves focus into it, and Escape brings focus back",
            module = "Accessibility",
            type = "Positive",
            severity = "High",
            category = "Regression",
            tags = {"accessibility", "keyboard", "focus", "modal", "mobile"}
    )
    @Test
    public void dossierTakesAndReturnsFocus() {
        LoggerUtils.positiveFlow("Dossier keyboard focus");

        new AccessibilityFlow().verifyDossierKeyboardFocus();
    }

    @TestInfo(
            id = PortfolioTestIds.A11Y_UI_005,
            description = "A screen reader is told that the dossier is a modal dialog, and its name",
            module = "Accessibility",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"accessibility", "aria", "modal", "mobile"}
    )
    @Test
    public void dossierIsAnnouncedAsDialog() {
        LoggerUtils.positiveFlow("Dossier dialog semantics");

        new AccessibilityFlow().verifyDossierIsAnnouncedAsDialog();
    }
}
