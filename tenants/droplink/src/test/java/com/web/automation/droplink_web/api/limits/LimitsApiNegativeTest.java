package com.web.automation.droplink_web.api.limits;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.limits.pages.LimitsApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** What one client address may do. Needs a server started with its default limits (README.md). */
public class LimitsApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.LIM_AP_101, module = "Limits", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"limits", "negative"},
            description = "Can someone try codes until one works?")
    @Test
    public void tooManyJoinsAreRefused() {
        TestData testData = TestDataProvider.fromFile("LimitsApiNegativeTest.json");

        LoggerUtils.negativeFlow("One join too many");
        new LimitsApiFlow(SignallingServer.forCurrentRun()).verifyJoinsAreLimited(testData.getInt("allowed"), testData.getString("unknown_code"));
    }

    @TestInfo(id = DroplinkTestIds.LIM_AP_102, module = "Limits", type = "Negative", severity = "High", category = "Regression",
            tags = {"limits", "negative"},
            description = "Can one person use up all the rooms?")
    @Test
    public void tooManyNewRoomsAreRefused() {
        TestData testData = TestDataProvider.fromFile("LimitsApiNegativeTest.json");

        LoggerUtils.negativeFlow("One room too many");
        new LimitsApiFlow(SignallingServer.forCurrentRun()).verifyNewRoomsAreLimited(testData.getInt("allowed"));
    }

    @TestInfo(id = DroplinkTestIds.LIM_AP_103, module = "Limits", type = "Negative", severity = "High", category = "Regression",
            tags = {"limits", "negative"},
            description = "Can one person hold all the connections?")
    @Test
    public void tooManyConnectionsAreRefused() {
        TestData testData = TestDataProvider.fromFile("LimitsApiNegativeTest.json");

        LoggerUtils.negativeFlow("One connection too many");
        new LimitsApiFlow(SignallingServer.forCurrentRun()).verifyConnectionsAreLimited(testData.getInt("allowed"), testData.getInt("refused_status"));
    }

    @TestInfo(id = DroplinkTestIds.LIM_AP_104, module = "Limits", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"limits", "negative"},
            description = "Can someone get round the join limit with a header they invent?")
    @Test
    public void forwardedForHeaderChangesNothing() {
        TestData testData = TestDataProvider.fromFile("LimitsApiNegativeTest.json");

        LoggerUtils.negativeFlow("Invented X-Forwarded-For");
        new LimitsApiFlow(SignallingServer.forCurrentRun()).verifyForwardedForIsIgnored(testData.getInt("allowed"), testData.getString("unknown_code"));
    }
}
