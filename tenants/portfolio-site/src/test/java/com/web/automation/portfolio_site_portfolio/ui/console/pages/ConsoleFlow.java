package com.web.automation.portfolio_site_portfolio.ui.console.pages;

import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.ui.quality.ConsoleErrors;

/**
 * Walks the page as a reader does, so that lazily loaded parts run, then asks the browser console. Known errors are
 * allowed by defect name in app.yml ({@code framework.quality.console.allow.*}).
 */
public class ConsoleFlow {

    public void readEverySection() {
        PageScroll.throughEverySection();
    }

    public void verifyNoConsoleErrors() {
        ConsoleErrors.verifyNone("Portfolio page");
    }
}
