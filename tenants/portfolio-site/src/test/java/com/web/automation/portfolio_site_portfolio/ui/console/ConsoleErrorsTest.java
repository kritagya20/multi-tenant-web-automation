package com.web.automation.portfolio_site_portfolio.ui.console;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.console.pages.ConsoleFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * Errors in the browser console are what a crash or a broken file looks like before a visitor notices. Chrome and Edge
 * only; skipped elsewhere.
 */
public class ConsoleErrorsTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.CSL_UI_001,
            description = "Reading the whole page logs no errors to the browser console",
            module = "Console",
            type = "Positive",
            severity = "High",
            category = "Smoke",
            tags = {"console", "quality"}
    )
    @Test
    public void pageLogsNoConsoleErrors() {
        LoggerUtils.positiveFlow("Console errors while reading the page");

        ConsoleFlow consoleFlow = new ConsoleFlow();
        consoleFlow.readEverySection();
        consoleFlow.verifyNoConsoleErrors();
    }
}
