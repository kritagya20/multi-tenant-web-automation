package com.web.automation.portfolio_site_portfolio.constants;

/**
 * Test ids of the portfolio site, in one place. Every {@code @TestInfo(id = ...)} of this app points at a constant here,
 * so an id is changed once and every test and report follows.
 *
 * <p>Format {@code <TENANT>-<APP>-<MODULE>-<TYPE>-<NNN>}: NNN starts with 0 for a positive test and 1 for a negative
 * test, the last two digits are the sequence inside the module. An id is permanent and a retired number is never
 * reused.</p>
 */
public final class PortfolioTestIds {

    private PortfolioTestIds() {
    }

    // Hero (UI)
    public static final String HRO_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-HRO-UI-001"; // HeroTest#heroIntroducesOwner
    public static final String HRO_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-HRO-UI-002"; // HeroTest#exploreLeadsToAbout
    public static final String HRO_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-HRO-UI-003"; // HeroTest#resumeLinkServesPdf
    public static final String HRO_UI_004 = "PORTFOLIO-SITE-PORTFOLIO-HRO-UI-004"; // HeroTest#skillTagOpensItsProject

    // About (UI)
    public static final String ABT_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-ABT-UI-001"; // AboutTest#terminalTabsSwitchOutput
    public static final String ABT_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-ABT-UI-002"; // AboutTest#terminalExpandsOnPhones

    // Experience (UI)
    public static final String EXP_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-EXP-UI-001"; // ExperienceTest#everyRoleShowsItsHighlights
    public static final String EXP_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-EXP-UI-002"; // ExperienceTest#everyCardOpensItsDossierOnPhones
    public static final String EXP_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-EXP-UI-003"; // ExperienceTest#dossierClosesWithEscapeAndBackdrop

    // Projects (UI)
    public static final String PRJ_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-PRJ-UI-001"; // ProjectsTest#carouselStepsThroughEveryProject
    public static final String PRJ_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-PRJ-UI-002"; // ProjectsTest#arrowKeysMoveCarousel
    public static final String PRJ_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-PRJ-UI-003"; // ProjectsTest#projectLinksPointToRepositories

    // Footer and socials (UI)
    public static final String FTR_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-FTR-UI-001"; // FooterTest#visitorCountComesFromStatsFile
    public static final String FTR_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-FTR-UI-002"; // FooterTest#statsFileIsFresh
    public static final String FTR_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-FTR-UI-003"; // FooterTest#socialLinksPointToProfiles
    public static final String FTR_UI_101 = "PORTFOLIO-SITE-PORTFOLIO-FTR-UI-101"; // FooterTest#visitorCountFallsBackWhenStatsUnavailable

    // Navigation (UI)
    public static final String NAV_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-NAV-UI-001"; // NavigationTest#headerAppearsOnScroll
    public static final String NAV_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-NAV-UI-002"; // NavigationTest#navLinksReachEverySection
    public static final String NAV_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-NAV-UI-003"; // MobileNavigationTest#menuOpensAndCloses
    public static final String NAV_UI_004 = "PORTFOLIO-SITE-PORTFOLIO-NAV-UI-004"; // MobileNavigationTest#menuLinksReachEverySection
    public static final String NAV_UI_005 = "PORTFOLIO-SITE-PORTFOLIO-NAV-UI-005"; // MobileNavigationTest#menuSocialsAndThemeButtons

    // Theme (UI)
    public static final String THM_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-THM-UI-001"; // ThemeTest#toggleCyclesThroughThemes
    public static final String THM_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-THM-UI-002"; // ThemeTest#chosenThemeSurvivesReload

    // Resilience (UI)
    public static final String RES_UI_101 = "PORTFOLIO-SITE-PORTFOLIO-RES-UI-101"; // NoWebGlTest#contentRendersWithoutWebGl

    // Console (UI)
    public static final String CSL_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-CSL-UI-001"; // ConsoleErrorsTest#pageLogsNoConsoleErrors

    // SEO and sharing (UI)
    public static final String SEO_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-SEO-UI-001"; // SeoTest#titleAndDescriptionAreSet
    public static final String SEO_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-SEO-UI-002"; // SeoTest#oneCanonicalAddress
    public static final String SEO_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-SEO-UI-003"; // SeoTest#structuredDataDescribesThePage
    public static final String SEO_UI_004 = "PORTFOLIO-SITE-PORTFOLIO-SEO-UI-004"; // SeoTest#sharePreviewHasAnImage
    public static final String SEO_UI_005 = "PORTFOLIO-SITE-PORTFOLIO-SEO-UI-005"; // SeoTest#pageDeclaresAnIcon

    // Accessibility (UI)
    public static final String A11Y_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-A11Y-UI-001"; // AccessibilityTest#pageHasNoViolationsInEachTheme
    public static final String A11Y_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-A11Y-UI-002"; // AccessibilityTest#phoneMenuHasNoViolations
    public static final String A11Y_UI_003 = "PORTFOLIO-SITE-PORTFOLIO-A11Y-UI-003"; // AccessibilityTest#dossierHasNoViolations
    public static final String A11Y_UI_004 = "PORTFOLIO-SITE-PORTFOLIO-A11Y-UI-004"; // KeyboardAccessibilityTest#dossierTakesAndReturnsFocus
    public static final String A11Y_UI_005 = "PORTFOLIO-SITE-PORTFOLIO-A11Y-UI-005"; // KeyboardAccessibilityTest#dossierIsAnnouncedAsDialog

    // Contact (UI)
    public static final String CON_UI_001 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-001"; // ContactTest#validMessageOpensMailClient
    public static final String CON_UI_002 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-002"; // ContactTest#minimumLengthValuesAreAccepted
    public static final String CON_UI_101 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-101"; // ContactNegativeTest#emptyFormShowsEveryRequiredMessage
    public static final String CON_UI_102 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-102"; // ContactNegativeTest#shortNameIsRejected
    public static final String CON_UI_103 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-103"; // ContactNegativeTest#invalidEmailIsRejected
    public static final String CON_UI_104 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-104"; // ContactNegativeTest#shortMessageIsRejected
    public static final String CON_UI_105 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-105"; // ContactNegativeTest#whitespaceOnlyNameIsRequired
    public static final String CON_UI_106 = "PORTFOLIO-SITE-PORTFOLIO-CON-UI-106"; // ContactNegativeTest#errorClearsWhenFieldIsCorrected
}
