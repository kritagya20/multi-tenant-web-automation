package com.web.automation.droplink_web.api.serverLog;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.serverLog.pages.ServerLogApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.ServerLog;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The server keeps no record of who met whom. */
public class ServerLogApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.LOG_AP_101, module = "Server log", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"serverLog", "negative"},
            description = "Could somebody who reads the server log learn a code, a token or an address?")
    @Test
    public void logKeepsSecretsOut() {
        TestData testData = TestDataProvider.fromFile("ServerLogApiNegativeTest.json");

        LoggerUtils.negativeFlow("A whole session, then the server log");
        new ServerLogApiFlow(SignallingServer.forCurrentRun(), ServerLog.forCurrentRun())
                .verifySessionLeavesNoSecretsInTheLog(testData.getString("signal_data"));
    }
}
