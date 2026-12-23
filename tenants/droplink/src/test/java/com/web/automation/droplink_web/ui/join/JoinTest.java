package com.web.automation.droplink_web.ui.join;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.constants.EndScreen;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.ui.approval.pages.ApprovalFlow;
import com.web.automation.droplink_web.ui.ended.pages.EndedFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.join.pages.JoinFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Locale;

/** An opened invitation waits for the person to decide, and joining shows both people the same number. */
public class JoinTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.JON_UI_004, module = "Join", type = "Positive", severity = "High", category = "Regression",
            tags = {"join", "positive"},
            description = "A person who does not want to join gets the normal page, and nobody learns the link was opened")
    @Test
    public void notNowForgetsTheInvitation() {
        TestData testData = TestDataProvider.fromFile("JoinTest.json");

        LoggerUtils.positiveFlow("Not now");
        JoinFlow joinFlow = new JoinFlow();
        InviteLink link = InviteLink.toNoRoom(testData.getString("code"));
        joinFlow.openLink(link);
        joinFlow.verifyInvitedBy(link);
        joinFlow.verifyNotNowForgetsInvitation();
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_005, module = "Join", type = "Positive", severity = "Low", category = "Regression",
            tags = {"join", "positive"},
            description = "A link opened in a tab that already shows Droplink is read too")
    @Test
    public void linkOpenedInTheSameTabIsRead() {
        TestData testData = TestDataProvider.fromFile("JoinTest.json");

        LoggerUtils.positiveFlow("Link in the same tab");
        JoinFlow joinFlow = new JoinFlow();
        InviteLink link = InviteLink.toNoRoom(testData.getString("code"));
        joinFlow.openLinkInSameTab(link);
        joinFlow.verifyInvitedBy(link);
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_001, module = "Join", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"join", "positive"},
            description = "Two people can tell that they reached each other, because both see the same number")
    @Test
    public void bothSeeTheSameNumber() {
        LoggerUtils.positiveFlow("Join by link");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.askByLink(pairing.invite());
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_002, module = "Join", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"join", "positive"},
            description = "A code read over the phone works in lower case, with spaces, and with letters that look like digits")
    @Test
    public void typedCodeIsForgiving() {
        TestData testData = TestDataProvider.fromFile("JoinTest.json");

        LoggerUtils.positiveFlow("Ways to type a code");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        JoinFlow joinFlow = new JoinFlow();
        InviteLink link = pairing.invite();
        for (String typed : List.of(link.shownCode().toLowerCase(Locale.ROOT), String.join(" ", link.code().split("")))) {
            pairing.askByTyping(typed);
            joiner.run(() -> new ApprovalFlow().walkAway());
            new InviteFlow().verifyStillWaiting(link);
        }

        // Codes are random, so an invitation with these digits cannot be arranged: what is asked for shows how it was read
        joiner.run(() -> {
            joinFlow.joinByTyping(testData.getString("look_alikes"));
            new EndedFlow().verifyEnded(EndScreen.INVITATION_DEAD);
            joinFlow.verifyCodeSentToServer(testData.getString("meant"));
        });
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_003, module = "Join", type = "Positive", severity = "High", category = "Regression",
            tags = {"join", "positive"},
            description = "A link pasted into the code field is as good as an opened one")
    @Test
    public void pastedLinkGivesACheckedLine() {
        LoggerUtils.positiveFlow("Paste the link");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.askByTyping(pairing.invite().url());
        pairing.approve();
        pairing.verifyConnectedAndChecked();
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_006, module = "Join", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"join", "positive"},
            description = "Somebody who cancels stops ringing at the creator, and can try again")
    @Test
    public void joinerCanWalkAwayAndComeBack() {
        LoggerUtils.positiveFlow("Walk away and come back");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        InviteLink link = pairing.invite();

        pairing.askByLink(link);
        joiner.run(() -> new ApprovalFlow().walkAway());
        new InviteFlow().verifyStillWaiting(link);

        pairing.connectByLink(link);
    }
}
