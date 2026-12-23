package com.web.automation.portfolio_site_portfolio.ui.resilience;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.resilience.pages.ResilienceFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The background starfield is drawn with WebGL (three.js). Browsers without WebGL exist: GPUs on Chrome's blocklist,
 * hardware acceleration turned off, some virtual machines and remote desktops. Without WebGL the decoration may go,
 * the content must stay.
 */
public class NoWebGlTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.RES_UI_101,
            description = "Without WebGL the page still shows its content",
            module = "Resilience",
            type = "Negative",
            severity = "Critical",
            category = "Regression",
            tags = {"resilience", "webgl", "compatibility"}
    )
    @Test
    public void contentRendersWithoutWebGl() {
        LoggerUtils.negativeFlow("Page without WebGL");

        new ResilienceFlow().verifyContentWithoutWebGl();
    }
}
