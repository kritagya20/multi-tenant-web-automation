package com.web.automation.portfolio_site_portfolio.helpers;

import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.browser.BrowserViewport;

/**
 * The screen sizes the site is checked at. The site switches to its phone layout below 768 px: a top bar with a
 * menu drawer instead of the floating header, a collapsed terminal and role dossiers instead of inline highlights.
 */
public final class Viewports {

    // A common phone size (CSS pixels)
    public static final int PHONE_WIDTH = 390;
    public static final int PHONE_HEIGHT = 844;

    private Viewports() {
    }

    // Switches to a touch phone and reloads, so code that reads the screen size on load sees the phone too
    public static void usePhone() {
        BrowserViewport.set(PHONE_WIDTH, PHONE_HEIGHT, true);
        BrowserActions.refreshBrowser();
    }
}
