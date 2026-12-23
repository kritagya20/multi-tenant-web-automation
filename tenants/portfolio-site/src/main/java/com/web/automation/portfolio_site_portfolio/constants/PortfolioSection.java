package com.web.automation.portfolio_site_portfolio.constants;

/**
 * The page sections under test, in page order: the id of each section element and the label of its navigation link.
 * The site also has a Playground section, which is not tested (it is being removed from the site).
 */
public enum PortfolioSection {

    HOME("home", "Home"),
    ABOUT("about", "About"),
    EXPERIENCE("experience", "Experience"),
    PROJECTS("projects", "Projects"),
    CONTACT("contact", "Contact");

    private final String elementId;
    private final String navLabel;

    PortfolioSection(String elementId, String navLabel) {
        this.elementId = elementId;
        this.navLabel = navLabel;
    }

    public String elementId() {
        return elementId;
    }

    public String navLabel() {
        return navLabel;
    }
}
