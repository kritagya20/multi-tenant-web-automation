package com.web.automation.droplink_web.ui.approval;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.constants.EndScreen;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.ui.ended.pages.EndedFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.join.pages.JoinFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The creator does not let somebody in. */
public class ApprovalNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.APR_UI_101, module = "Approval", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"approval", "negative"},
            description = "Does somebody with the wrong number stay out, while the invitation goes on?")
    @Test
    public void refusedJoinerStaysOut() {
        LoggerUtils.negativeFlow("Refuse");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        InviteLink link = pairing.invite();
        pairing.askByLink(link);
        pairing.refuse();

        joiner.run(() -> new EndedFlow().verifyEnded(EndScreen.TURNED_AWAY));
        new InviteFlow().verifyStillWaiting(link);
    }

    @TestInfo(id = DroplinkTestIds.APR_UI_102, module = "Approval", type = "Negative", severity = "High", category = "Regression",
            tags = {"approval", "negative"},
            description = "Can the right person still use an invitation after a stranger was refused?")
    @Test
    public void rightPersonGetsInAfterAWrongOne() {
        LoggerUtils.negativeFlow("Refuse a stranger, then approve");
        PairingFlow withStranger = new PairingFlow(creator(), openBrowser("stranger"));
        PairingFlow withFriend = new PairingFlow(creator(), openBrowser("friend"));
        InviteLink link = withStranger.invite();
        withStranger.askByLink(link);
        withStranger.refuse();
        new InviteFlow().verifyStillWaiting(link);

        withFriend.connectByLink(link);
    }

    @TestInfo(id = DroplinkTestIds.APR_UI_103, module = "Approval", type = "Negative", severity = "High", category = "Regression",
            tags = {"approval", "negative"},
            description = "Does an invitation close when strangers keep trying it?")
    @Test
    public void threeRefusalsCloseTheInvitation() {
        TestData testData = TestDataProvider.fromFile("ApprovalNegativeTest.json");

        LoggerUtils.negativeFlow("Refuse three times");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        EndedFlow endedFlow = new EndedFlow();
        InviteLink link = pairing.invite();
        for (int refusal = 1; refusal <= testData.getInt("refusals"); refusal++) {
            pairing.askByLink(link);
            pairing.refuse();
            joiner.run(() -> endedFlow.verifyEnded(EndScreen.TURNED_AWAY));
        }

        endedFlow.verifyEnded(EndScreen.INVITATION_CLOSED);
        joiner.run(() -> {
            new JoinFlow().joinByLink(link);
            endedFlow.verifyEnded(EndScreen.INVITATION_DEAD);
        });
    }
}
