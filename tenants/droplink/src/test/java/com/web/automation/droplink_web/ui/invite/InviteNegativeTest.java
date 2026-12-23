package com.web.automation.droplink_web.ui.invite;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.constants.EndScreen;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.ui.ended.pages.EndedFlow;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.join.pages.JoinFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** Invitations that nobody answers, or that are over before somebody does. */
public class InviteNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.INV_UI_101, module = "Invite", type = "Negative", severity = "High", category = "Regression",
            tags = {"invite", "negative"},
            description = "Is a person told what to do when the browser does not let the page copy?")
    @Test
    public void refusedCopyIsExplained() {
        TestData testData = TestDataProvider.fromFile("InviteNegativeTest.json");

        LoggerUtils.negativeFlow("Copying is blocked");
        new HomeFlow().inviteWithoutFile();
        new InviteFlow().verifyRefusedCopyIsExplained(testData.getString("advice"));
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_102, module = "Invite", type = "Negative", severity = "High", category = "Regression",
            tags = {"invite", "negative"},
            description = "Does a link stop working when the person who made it reloads the page?")
    @Test
    public void reloadEndsTheInvitation() {
        LoggerUtils.negativeFlow("Reload the inviting page");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        InviteLink link = pairing.invite();

        JoinFlow joinFlow = new JoinFlow();
        joinFlow.reload();
        new HomeFlow().verifyHome();
        joiner.run(() -> {
            joinFlow.joinByLink(link);
            new EndedFlow().verifyEnded(EndScreen.INVITATION_DEAD);
        });
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_103, module = "Invite", type = "Negative", severity = "Critical", category = "Smoke",
            tags = {"invite", "negative"},
            description = "Can a chat app open the link for a preview without asking to join?")
    @Test
    public void openedLinkDoesNothingByItself() {
        LoggerUtils.negativeFlow("Open the link only");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        InviteLink link = pairing.invite();

        joiner.run(() -> {
            JoinFlow joinFlow = new JoinFlow();
            joinFlow.openLink(link);
            joinFlow.verifyInvitedBy(link);
        });
        new InviteFlow().verifyStillWaiting(link);
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_104, module = "Invite", type = "Negative", severity = "High", category = "Regression",
            tags = {"invite", "negative"},
            description = "Does a link stop working once its invitation is cancelled?")
    @Test
    public void cancelledInvitationIsDead() {
        LoggerUtils.negativeFlow("Cancel the invitation");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        InviteLink link = pairing.invite();

        new InviteFlow().cancel();
        new HomeFlow().verifyHome();
        joiner.run(() -> {
            new JoinFlow().joinByLink(link);
            new EndedFlow().verifyEnded(EndScreen.INVITATION_DEAD);
        });
    }
}
