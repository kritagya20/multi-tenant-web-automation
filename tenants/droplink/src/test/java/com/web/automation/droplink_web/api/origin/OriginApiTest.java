package com.web.automation.droplink_web.api.origin;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.origin.pages.OriginApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** Our own page may talk to the server. */
public class OriginApiTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.ORG_AP_001, module = "Origin", type = "Positive", severity = "Critical", category = "Sanity",
            tags = {"origin", "positive"},
            description = "A visitor of our own page can connect")
    @Test
    public void ourSiteMayConnect() {
        TestData testData = TestDataProvider.fromFile("OriginApiTest.json");

        LoggerUtils.positiveFlow("Connection from our own site");
        new OriginApiFlow(SignallingServer.forCurrentRun()).verifyOurSite(testData.getInt("status"));
    }
}
