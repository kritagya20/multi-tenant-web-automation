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

/**
 * Other pages may not use the server, and nobody may choose the address the limits are counted by.
 * forgedClientAddressIsRefusedLive runs in the live suite only: Cloudflare refuses the header, and there is no
 * Cloudflare in front of a local server.
 */
public class OriginApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.ORG_AP_101, module = "Origin", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"origin", "negative", "security"},
            description = "Can another website use our server from its visitors' browsers?")
    @Test
    public void otherSitesMayNotConnect() {
        TestData testData = TestDataProvider.fromFile("OriginApiNegativeTest.json");
        OriginApiFlow flow = new OriginApiFlow(SignallingServer.forCurrentRun());

        LoggerUtils.negativeFlow("Connection from another site");
        flow.verifyOrigin(testData.getString("origin"), testData.getInt("status"));
        LoggerUtils.negativeFlow("Connection without an origin");
        flow.verifyNoOrigin(testData.getInt("status"));
    }

    @TestInfo(id = DroplinkTestIds.ORG_AP_102, module = "Origin", type = "Negative", severity = "High", category = "Regression",
            tags = {"origin", "negative", "security"},
            description = "Is a connection refused when the server cannot tell whose it is?")
    @Test
    public void brokenClientAddressIsRefused() {
        TestData testData = TestDataProvider.fromFile("OriginApiNegativeTest.json");

        LoggerUtils.negativeFlow("Broken client address");
        new OriginApiFlow(SignallingServer.forCurrentRun()).verifyClientAddress(testData.getString("client_address"), testData.getInt("status"));
    }

    @TestInfo(id = DroplinkTestIds.ORG_AP_103, module = "Origin", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"origin", "negative", "security", "live"},
            description = "Can someone get round the limits on the live server by naming another address?")
    @Test
    public void forgedClientAddressIsRefusedLive() {
        TestData testData = TestDataProvider.fromFile("OriginApiNegativeTest.json");

        LoggerUtils.negativeFlow("Forged client address");
        new OriginApiFlow(SignallingServer.forCurrentRun()).verifyClientAddress(testData.getString("client_address"), testData.getInt("status"));
    }
}
