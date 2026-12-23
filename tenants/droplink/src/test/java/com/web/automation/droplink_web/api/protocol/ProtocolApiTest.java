package com.web.automation.droplink_web.api.protocol;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.protocol.pages.ProtocolApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The server answers a browser as its protocol says. The lives in the test data are the server's normal ones, so this
 * also fails when the server was started with the short settings of the expiry suite.
 */
public class ProtocolApiTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.PRO_AP_001, module = "Protocol", type = "Positive", severity = "Critical", category = "Sanity",
            tags = {"protocol", "positive"},
            description = "A person who creates an invitation gets a code to share and time to use it")
    @Test
    public void createAnswersWithCodeAndToken() {
        TestData testData = TestDataProvider.fromFile("ProtocolApiTest.json");

        LoggerUtils.positiveFlow("New room");
        new ProtocolApiFlow(SignallingServer.forCurrentRun()).verifyNewRoom(testData.getInt("code_length"), testData.getInt("token_length"),
                testData.getInt("code_life_seconds"), testData.getInt("room_life_seconds"));
    }
}
