package com.web.automation.droplink_web.api.rejoin;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.rejoin.pages.RejoinApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** A token brings back one device, once. */
public class RejoinApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.RJN_AP_101, module = "Rejoin", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"rejoin", "negative"},
            description = "Can someone take over a place with an old or invented token?")
    @Test
    public void spentOrUnknownTokenFails() {
        TestData testData = TestDataProvider.fromFile("RejoinApiNegativeTest.json");

        LoggerUtils.negativeFlow("Spent and unknown tokens");
        new RejoinApiFlow(SignallingServer.forCurrentRun()).verifySpentAndUnknownTokensFail(testData.getString("unknown_token"));
    }
}
