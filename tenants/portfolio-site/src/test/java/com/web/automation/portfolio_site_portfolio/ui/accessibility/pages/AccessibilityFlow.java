package com.web.automation.portfolio_site_portfolio.ui.accessibility.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.portfolio_site_portfolio.helpers.Viewports;
import com.web.automation.portfolio_site_portfolio.ui.navigation.pages.NavigationActions;
import com.web.automation.portfolio_site_portfolio.ui.theme.pages.ThemeFlow;
import com.web.automation.ui.locator.TestIdAttribute;
import com.web.automation.ui.quality.AccessibilityScan;
import com.web.automation.ui.wait.PageSettle;
import com.web.automation.utils.Verify;

import java.util.ArrayList;
import java.util.List;

/**
 * Brings the page into the states a visitor sees (each theme, the phone menu, a role dossier) and runs the
 * accessibility rules there; and walks the dossier with the keyboard. The theme and menu steps reuse those features'
 * own flow and actions.
 */
public class AccessibilityFlow {

    private final AccessibilityActions actions;

    public AccessibilityFlow() {
        this.actions = new AccessibilityActions();
    }

    // One scan per section, taken with the section in view and done fading in: axe measures contrast reliably only on
    // what is on screen, and text caught mid-fade has colours a visitor never sees. The findings are judged together.
    public void verifyWholePage(String label) {
        List<AccessibilityScan.Finding> findings = new ArrayList<>();
        for (PortfolioSection section : PortfolioSection.values()) {
            PageScroll.toSection(section);
            PageScroll.awaitSectionAtTop(section, 5);
            Verify.isTrue(section.navLabel() + " section has stopped animating", PageSettle.awaitStill("#" + section.elementId(), 10));
            findings.addAll(AccessibilityScan.scan("#" + section.elementId()));
        }
        AccessibilityScan.verify(label, findings);
    }

    public void verifyWholePageInTheme(String themeId) {
        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.revealThemeToggle();
        themeFlow.switchToTheme(themeId);
        verifyWholePage("Page in the " + themeId + " theme");
    }

    public void verifyPhoneMenu() {
        Viewports.usePhone();
        NavigationActions navigation = new NavigationActions();
        navigation.openMenu();
        Verify.isTrue("Menu drawer shown", actions.awaitDrawerShown());
        AccessibilityScan.verifyNoViolations("Phone menu", byTestId("navbar__menu_drawer"));
    }

    public void verifyDossier() {
        Viewports.usePhone();
        openFirstDossier();
        AccessibilityScan.verifyNoViolations("Role dossier", byTestId("experience__dossier_modal"));
    }

    // A keyboard user opens the dossier, lands inside it, closes it with Escape and is back where they were
    public void verifyDossierKeyboardFocus() {
        Viewports.usePhone();
        openFirstDossier();
        Verify.isTrue("Focus moves into the dossier when it opens", actions.isFocusInsideDossier());
        actions.pressEscape();
        Verify.isTrue("Dossier closed by Escape", actions.awaitDossierClosed());
        Verify.isTrue("Focus is back on the button that opened the dossier", actions.isFocusOnFirstDossierButton());
    }

    // Assistive technology learns a dialog opened, that it is modal, and what it is called
    public void verifyDossierIsAnnouncedAsDialog() {
        Viewports.usePhone();
        openFirstDossier();
        Verify.equals("Dossier role", "dialog", actions.getDossierAttribute("role"));
        Verify.equals("Dossier is modal (aria-modal)", "true", actions.getDossierAttribute("aria-modal"));
        String labelledBy = actions.getDossierAttribute("aria-labelledby");
        String label = actions.getDossierAttribute("aria-label");
        Verify.isTrue("Dossier has a name (aria-labelledby or aria-label)",
                (labelledBy != null && !labelledBy.isBlank()) || (label != null && !label.isBlank()));
    }

    // A CSS selector for the element with the given test id, so a scan judges that element only, not the page behind it
    private static String byTestId(String testId) {
        return "[" + TestIdAttribute.name() + "=\"" + testId + "\"]";
    }

    private void openFirstDossier() {
        PageScroll.toSection(PortfolioSection.EXPERIENCE);
        actions.openFirstDossierWithKeyboard();
        Verify.isTrue("Dossier shown", actions.awaitDossierShown());
    }
}
