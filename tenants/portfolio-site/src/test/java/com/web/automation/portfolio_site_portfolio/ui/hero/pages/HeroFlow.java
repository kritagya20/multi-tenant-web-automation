package com.web.automation.portfolio_site_portfolio.ui.hero.pages;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.browser.BrowserFetch;
import com.web.automation.utils.Verify;


public class HeroFlow {

    private final HeroActions actions;

    public HeroFlow() {
        this.actions = new HeroActions();
    }

    public void verifyIntroduction(String title, String typewriterLine) {
        Verify.equals("Hero title", title, actions.getTitle());
        Verify.equals("Typewriter line", typewriterLine, actions.awaitTypewriterText(typewriterLine));
    }

    // Explore is a plain #about link: it moves the page to About and records the section in the address
    public void exploreLeadsToAbout() {
        Verify.isFalse("About not at the top before Explore", PageScroll.isSectionAtTop(PortfolioSection.ABOUT));
        actions.clickExplore();
        Verify.isTrue("About section scrolled into view", PageScroll.awaitSectionAtTop(PortfolioSection.ABOUT, 5));
        Verify.isTrue("Address ends with #about", actions.getCurrentUrl().endsWith("#about"));
    }

    // A skill tag opens the project that shows the skill: the carousel comes into view on that project
    public void satelliteOpensProject(String label, String projectNumber) {
        actions.clickSatellite(label);
        Verify.isTrue("Project carousel in view", PageScroll.awaitInViewport(new HeroPage().projects__carousel_container, 5));
        Verify.equals("Project shown", projectNumber, actions.getProjectCounter());
    }

    public void verifySatelliteCount(int expected) {
        Verify.equals("Number of skill tags", String.valueOf(expected), String.valueOf(actions.getSatelliteCount()));
    }

    // The resume opens in a new tab and is served as a PDF
    public void verifyResumeLink() {
        String href = actions.getResumeHref();
        Verify.isTrue("Resume link points at a PDF", href.toLowerCase().endsWith(".pdf"));
        Verify.equals("Resume opens in a new tab", "_blank", actions.getResumeTarget());
        BrowserFetch.Response response = actions.fetchFromPage(href);
        Verify.equals("Resume HTTP status", "200", String.valueOf(response.status()));
        Verify.isTrue("Resume served as PDF (" + response.contentType() + ")", response.contentType().startsWith("application/pdf"));
    }
}
