package com.web.automation.portfolio_site_portfolio.ui.navigation.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.utils.Verify;

import java.util.Arrays;
import java.util.List;

public class NavigationFlow {

    private final NavigationActions actions;

    public NavigationFlow() {
        this.actions = new NavigationActions();
    }

    // The floating header stays out of the way on the hero and slides in once the visitor scrolls
    public void verifyHeaderAppearsOnScroll() {
        PageScroll.toTop();
        Verify.isTrue("Header hidden at the top of the page", actions.awaitHeaderShown(false));
        PageScroll.down(400);
        Verify.isTrue("Header shown after scrolling", actions.awaitHeaderShown(true));
        PageScroll.toTop();
        Verify.isTrue("Header hidden again back at the top", actions.awaitHeaderShown(false));
    }

    // Every tested section has a link, in page order
    public void verifyNavLinksInPageOrder() {
        List<String> labels = actions.getNavLinkLabels();
        List<String> expected = Arrays.stream(PortfolioSection.values()).map(PortfolioSection::navLabel).toList();
        List<String> tested = labels.stream().filter(expected::contains).toList();
        Verify.equals("Navigation links in page order", expected.toString(), tested.toString());
    }

    // Phones get a top bar with a menu button instead of the floating header
    public void verifyPhoneLayout() {
        Verify.isTrue("Menu button shown", actions.isHamburgerShown());
        PageScroll.down(400);
        Verify.isFalse("Floating header not shown on a phone", actions.isHeaderPresentAndShown());
        PageScroll.toTop();
    }

    // The drawer lists every tested section, locks the page behind it and closes from its close button
    public void verifyMenuOpensAndCloses() {
        actions.openMenu();
        Verify.isTrue("Menu drawer open", actions.awaitDrawerOpen());
        Verify.isTrue("Page behind the menu does not scroll", actions.isPageScrollLocked());
        List<String> expected = Arrays.stream(PortfolioSection.values()).map(PortfolioSection::navLabel).toList();
        List<String> tested = actions.getDrawerLinkLabels().stream().filter(expected::contains).toList();
        Verify.equals("Menu links in page order", expected.toString(), tested.toString());
        actions.closeMenu();
        Verify.isTrue("Menu drawer closed", actions.awaitDrawerClosed());
        Verify.isFalse("Page scrolls again", actions.isPageScrollLocked());
    }

    // A menu link closes the drawer and brings its section to the top
    public void goToSectionFromMenu(PortfolioSection section) {
        Verify.isFalse(section.navLabel() + " section not at the top before the tap", PageScroll.isSectionAtTop(section));
        actions.openMenu();
        Verify.isTrue("Menu drawer open", actions.awaitDrawerOpen());
        actions.clickDrawerLink(section.navLabel());
        Verify.isTrue("Menu drawer closed after the tap", actions.awaitDrawerClosed());
        Verify.isTrue(section.navLabel() + " section scrolled into view", PageScroll.awaitSectionAtTop(section, 5));
    }

    // The drawer's social icons go to the same places as the desktop socials dock
    public void verifyMenuSocialsMatchDock() {
        actions.openMenu();
        Verify.isTrue("Menu drawer open", actions.awaitDrawerOpen());
        Verify.equals("Menu social links match the socials dock", actions.getDockSocialHrefs().toString(),
                actions.getDrawerSocialHrefs().toString());
        actions.closeMenu();
        actions.awaitDrawerClosed();
    }

    // Both phone theme buttons move to the next theme
    public void verifyPhoneThemeButtons() {
        String first = actions.getAppliedTheme();
        actions.clickTopBarTheme();
        String second = actions.getAppliedTheme();
        Verify.isFalse("Top bar button changed the theme (" + first + " -> " + second + ")", second.equals(first));
        actions.openMenu();
        Verify.isTrue("Menu drawer open", actions.awaitDrawerOpen());
        actions.clickDrawerTheme();
        String third = actions.getAppliedTheme();
        Verify.isFalse("Menu button changed the theme (" + second + " -> " + third + ")", third.equals(second));
    }

    // The link scrolls its section into view and becomes the active link. The page starts away from the section, so
    // only the click can bring it there.
    public void goToSectionAndVerify(PortfolioSection section) {
        if (section == PortfolioSection.HOME) {
            PageScroll.toSection(PortfolioSection.CONTACT);
        } else {
            PageScroll.toTop();
            PageScroll.down(400);
        }
        Verify.isTrue("Header shown", actions.awaitHeaderShown(true));
        Verify.isFalse(section.navLabel() + " section not at the top before the click", PageScroll.isSectionAtTop(section));
        actions.clickNavLink(section.navLabel());
        Verify.isTrue(section.navLabel() + " section scrolled into view", PageScroll.awaitSectionAtTop(section, 5));
        Verify.equals("Active navigation link", section.navLabel(), actions.awaitActiveNavLink(section.navLabel()));
    }
}
