package com.web.automation.portfolio_site_portfolio.ui.resilience.pages;

import com.web.automation.ui.actions.ElementStateQueries;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;

public class ResilienceActions extends BaseActions<ResiliencePage> {

    // Makes every canvas refuse a WebGL context, as on a device whose GPU is blocklisted or turned off
    private static final String DISABLE_WEBGL =
            "(function () {"
                    + "  var original = HTMLCanvasElement.prototype.getContext;"
                    + "  HTMLCanvasElement.prototype.getContext = function (type) {"
                    + "    if (/webgl/i.test(String(type))) { return null; }"
                    + "    return original.apply(this, arguments);"
                    + "  };"
                    + "})();";

    public ResilienceActions() {
        super(ResiliencePage::new);
    }

    public void reloadWithoutWebGl() {
        BrowserActions.runBeforeEveryPageLoad(DISABLE_WEBGL);
        BrowserActions.refreshBrowser();
    }

    public boolean isHeroTitleShown() {
        return ElementStateQueries.isElementPresent(page.hero__title_heading, 5);
    }

    public boolean isContactFormPresent() {
        return ElementStateQueries.isElementPresent(page.contact__message_form, 2);
    }
}
