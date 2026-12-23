package com.web.automation.portfolio_site_portfolio.ui.about.pages;

import com.web.automation.utils.Verify;

public class AboutFlow {

    // The command line each tab prints at the top of the terminal
    private static final String PROFILE_COMMAND = "cat profile.json";
    private static final String ARCHITECTURE_COMMAND = "./architecture.sh";

    private final AboutActions actions;
    private final AboutPage page;

    public AboutFlow() {
        this.actions = new AboutActions();
        this.page = new AboutPage();
    }

    public void openAboutSection() {
        actions.scrollToTerminal();
    }

    // profile.json is open by default; each tab shows only its own output
    public void verifyTerminalTabs() {
        verifyProfileTabShown();

        actions.clickArchitectureTab();
        Verify.isTrue("architecture.sh tab active", actions.isTabActive(page.about__architecture_tab));
        Verify.isFalse("profile.json tab inactive", actions.isTabActive(page.about__profile_tab));
        String architecture = actions.getTerminalText();
        Verify.isTrue("Terminal runs architecture.sh", architecture.contains(ARCHITECTURE_COMMAND));
        Verify.isFalse("profile.json output hidden", architecture.contains(PROFILE_COMMAND));

        actions.clickProfileTab();
        verifyProfileTabShown();
    }

    // Phones only: the expand toggle and the window's zoom button both open and close the full terminal
    public void verifyTerminalExpandToggle() {
        Verify.isFalse("Terminal collapsed at first", actions.isTerminalExpanded());
        Verify.equals("Toggle reports collapsed", "false", actions.getExpandToggleState());

        actions.clickExpandToggle();
        Verify.isTrue("Terminal expanded", actions.isTerminalExpanded());
        Verify.equals("Toggle reports expanded", "true", actions.getExpandToggleState());
        Verify.isTrue("Toggle offers to collapse", actions.getExpandToggleText().contains("Collapse"));

        actions.clickZoomButton();
        Verify.isFalse("Zoom button collapses the terminal again", actions.isTerminalExpanded());
        Verify.equals("Toggle reports collapsed again", "false", actions.getExpandToggleState());
    }

    private void verifyProfileTabShown() {
        Verify.isTrue("profile.json tab active", actions.isTabActive(page.about__profile_tab));
        Verify.isFalse("architecture.sh tab inactive", actions.isTabActive(page.about__architecture_tab));
        String profile = actions.getTerminalText();
        Verify.isTrue("Terminal prints profile.json", profile.contains(PROFILE_COMMAND));
        Verify.isFalse("architecture.sh output hidden", profile.contains(ARCHITECTURE_COMMAND));
    }
}
