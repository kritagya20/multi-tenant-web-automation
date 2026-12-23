package com.web.automation.droplink_web.helpers;

import com.web.automation.core.context.RunContext;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.ui.setup.BrowserSetup;
import org.openqa.selenium.WebDriver;

/**
 * Root of every Droplink browser test. The first browser belongs to the creator, who invites; a test in which somebody
 * answers opens a browser for that person too. Every browser records what its page sends to a server.
 */
public class DroplinkBrowserSetup extends BrowserSetup {

    @Override
    protected String mainBrowserName() {
        return "creator";
    }

    protected final BrowserSession creator() {
        return mainBrowser();
    }

    @Override
    protected void prepareBrowser(WebDriver driver, RunContext run) {
        WebSocketRecorder.install();
    }
}
