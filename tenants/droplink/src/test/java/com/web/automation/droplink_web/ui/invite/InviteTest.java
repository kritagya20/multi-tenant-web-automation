package com.web.automation.droplink_web.ui.invite;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** Sharing an invitation: link, QR code, typed code and the share menu of a phone. */
public class InviteTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.INV_UI_001, module = "Invite", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"invite", "positive"},
            description = "The link and the code on screen lead to the same invitation")
    @Test
    public void linkAndCodeBelongTogether() {
        LoggerUtils.positiveFlow("Copy the link");
        new HomeFlow().inviteWithoutFile();
        InviteFlow inviteFlow = new InviteFlow();
        inviteFlow.verifyInvitationWithoutFile();
        inviteFlow.verifyCodeBelongsTo(inviteFlow.copyLink());
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_002, module = "Invite", type = "Positive", severity = "High", category = "Regression",
            tags = {"invite", "positive"},
            description = "A person sees that the link was copied, and can copy it again")
    @Test
    public void copyingIsConfirmed() {
        TestData testData = TestDataProvider.fromFile("InviteTest.json");

        LoggerUtils.positiveFlow("Copy is confirmed");
        new HomeFlow().inviteWithoutFile();
        new InviteFlow().verifyCopyIsConfirmed(testData.getString("advice"));
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_003, module = "Invite", type = "Positive", severity = "High", category = "Regression",
            tags = {"invite", "positive"},
            description = "Somebody who scans the QR code gets the same invitation as with the link")
    @Test
    public void qrCodeHoldsTheLink() {
        LoggerUtils.positiveFlow("Scan the QR code");
        new HomeFlow().inviteWithoutFile();
        InviteFlow inviteFlow = new InviteFlow();
        inviteFlow.verifyQrCodeHolds(inviteFlow.copyLink());
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_004, module = "Invite", type = "Positive", severity = "Low", category = "Regression",
            tags = {"invite", "positive"},
            description = "A person sees how long the invitation still works")
    @Test
    public void countdownRuns() {
        LoggerUtils.positiveFlow("Countdown");
        new HomeFlow().inviteWithoutFile();
        new InviteFlow().verifyCountdownRuns();
    }

    @TestInfo(id = DroplinkTestIds.INV_UI_005, module = "Invite", type = "Positive", severity = "High", category = "Regression",
            tags = {"invite", "positive"},
            description = "On a phone the invitation goes to the share menu")
    @Test
    public void shareMenuGetsTheLink() {
        LoggerUtils.positiveFlow("Share the link");
        InviteFlow inviteFlow = new InviteFlow();
        inviteFlow.useDeviceThatCanShare();
        new HomeFlow().inviteWithoutFile();
        inviteFlow.verifySharePassesOn(inviteFlow.copyLink());
    }
}
