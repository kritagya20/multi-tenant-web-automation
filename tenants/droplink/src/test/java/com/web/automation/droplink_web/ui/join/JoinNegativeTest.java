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

/** Codes and links that cannot work: some are caught on the page, the others by the server. */
public class JoinNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.JON_UI_101, module = "Join", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"join", "negative"},
            description = "Is a person who mistypes a code told at once what a code looks like?")
    @Test
    public void textThatIsNoCodeIsRefused() {
        TestData testData = TestDataProvider.fromFile("JoinNegativeTest.json");

        LoggerUtils.negativeFlow("Text that is no code");
        JoinFlow joinFlow = new JoinFlow();
        for (String code : testData.getArray("codes")) {
            joinFlow.verifyCodeIsRefused(code, testData.getString("error"));
        }
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_103, module = "Join", type = "Negative", severity = "High", category = "Regression",
            tags = {"join", "negative"},
            description = "Is a person told when a link was not copied completely?")
    @Test
    public void damagedLinkWarns() {
        TestData testData = TestDataProvider.fromFile("JoinNegativeTest.json");

        LoggerUtils.negativeFlow("Damaged links");
        JoinFlow joinFlow = new JoinFlow();
        for (List<String> link : testData.getList("links", "kind", "after_hash")) {
            LoggerUtils.bold("Link with " + link.get(0));
            joinFlow.verifyDamagedLinkWarns(link.get(1), testData.getString("warning"));
        }
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_102, module = "Join", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"join", "negative"},
            description = "Does somebody who guesses codes learn nothing about which ones exist?")
    @Test
    public void deadCodesLookAlike() {
        TestData testData = TestDataProvider.fromFile("JoinNegativeTest.json");

        LoggerUtils.negativeFlow("Unknown, cancelled and used code");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        BrowserSession guesser = openBrowser("guesser");
        InviteLink cancelled = pairing.invite();
        new InviteFlow().cancel();
        InviteLink used = pairing.connect();

        guesser.run(() -> {
            JoinFlow joinFlow = new JoinFlow();
            EndedFlow endedFlow = new EndedFlow();
            for (String code : List.of(testData.getString("unknown_code"), cancelled.code(), used.code())) {
                joinFlow.joinByTyping(code);
                endedFlow.verifyEnded(EndScreen.INVITATION_DEAD);
            }
        });
        pairing.verifyConnectedAndChecked();
    }

    @TestInfo(id = DroplinkTestIds.JON_UI_104, module = "Join", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"join", "negative"},
            description = "Can nobody push in while somebody else is waiting to be let in?")
    @Test
    public void secondPersonIsTurnedAway() {
        LoggerUtils.negativeFlow("Two people at the door");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        BrowserSession stranger = openBrowser("stranger");
        InviteLink link = pairing.invite();
        String number = pairing.askByLink(link);

        stranger.run(() -> {
            new JoinFlow().joinByLink(link);
            new EndedFlow().verifyEnded(EndScreen.SOMEONE_ELSE_ASKS);
        });
        new ApprovalFlow().verifyAskedAbout(number);
        pairing.approve();
        pairing.verifyConnectedAndChecked();
    }
}
