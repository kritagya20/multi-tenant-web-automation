package com.web.automation.droplink_web.ui.approval;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.line.pages.LineFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The creator lets somebody in. */
public class ApprovalTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.APR_UI_001, module = "Approval", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"approval", "positive"},
            description = "Once the creator says yes, both people are connected")
    @Test
    public void approvingConnectsBoth() {
        LoggerUtils.positiveFlow("Approve");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.askByLink(pairing.invite());
        pairing.approve();
        pairing.onBoth(() -> new LineFlow().verifyConnected());
    }
}
