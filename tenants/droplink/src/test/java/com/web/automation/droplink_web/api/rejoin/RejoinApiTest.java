package com.web.automation.droplink_web.api.rejoin;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.api.rejoin.pages.RejoinApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** A device that lost its connection comes back to the same room. */
public class RejoinApiTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.RJN_AP_001, module = "Rejoin", type = "Positive", severity = "Critical", category = "Sanity",
            tags = {"rejoin", "positive"},
            description = "A person whose connection dropped gets the place back, and the old connection ends")
    @Test
    public void rejoinGivesANewToken() {
        LoggerUtils.positiveFlow("Rejoin while paired");
        new RejoinApiFlow(SignallingServer.forCurrentRun()).verifyRejoinReplacesTheOldConnection();
    }

    @TestInfo(id = DroplinkTestIds.RJN_AP_002, module = "Rejoin", type = "Positive", severity = "Critical", category = "Sanity",
            tags = {"rejoin", "positive"},
            description = "A person whose connection drops again during the return can still come back")
    @Test
    public void lostReplyLocksNobodyOut() {
        LoggerUtils.positiveFlow("Rejoin after a lost reply");
        new RejoinApiFlow(SignallingServer.forCurrentRun()).verifyOldTokenWorksUntilTheNewOneArrived();
    }
}
