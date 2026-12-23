package com.web.automation.portfolio_site_portfolio.ui.resilience.pages;

import com.web.automation.utils.Verify;

public class ResilienceFlow {

    private final ResilienceActions actions;

    public ResilienceFlow() {
        this.actions = new ResilienceActions();
    }

    // The animated starfield needs WebGL; the content does not, so it must still be there without it
    public void verifyContentWithoutWebGl() {
        actions.reloadWithoutWebGl();
        Verify.isTrue("Hero title shown without WebGL", actions.isHeroTitleShown());
        Verify.isTrue("Contact form present without WebGL", actions.isContactFormPresent());
    }
}
