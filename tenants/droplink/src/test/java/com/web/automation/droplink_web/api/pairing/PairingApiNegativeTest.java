package com.web.automation.droplink_web.api.pairing;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.pairing.pages.PairingApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** Only the person the creator saw and approved gets in. */
public class PairingApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.PAR_AP_101, module = "Pairing", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"pairing", "negative"},
            description = "Can a late yes let in somebody other than the person it was meant for?")
    @Test
    public void staleRequestCannotBeApproved() {
        TestData testData = TestDataProvider.fromFile("PairingApiNegativeTest.json");

        LoggerUtils.negativeFlow("Approval of a request that is gone");
        new PairingApiFlow(SignallingServer.forCurrentRun()).verifyStaleRequestLetsNobodyIn(testData.getString("stale_request_id"));
    }

    @TestInfo(id = DroplinkTestIds.PAR_AP_102, module = "Pairing", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"pairing", "negative"},
            description = "Can someone who guesses codes learn which ones existed?")
    @Test
    public void deadCodesGiveOneAnswer() {
        TestData testData = TestDataProvider.fromFile("PairingApiNegativeTest.json");

        LoggerUtils.negativeFlow("Unknown, used and left codes");
        new PairingApiFlow(SignallingServer.forCurrentRun()).verifyDeadCodesGiveOneAnswer(testData.getString("unknown_code"));
    }

    @TestInfo(id = DroplinkTestIds.PAR_AP_103, module = "Pairing", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"pairing", "negative"},
            description = "Can a third device push in while somebody waits?")
    @Test
    public void thirdDeviceIsTurnedAway() {
        LoggerUtils.negativeFlow("Third device");
        new PairingApiFlow(SignallingServer.forCurrentRun()).verifyThirdDeviceIsTurnedAway();
    }
}
