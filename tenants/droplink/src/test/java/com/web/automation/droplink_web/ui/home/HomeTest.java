package com.web.automation.droplink_web.ui.home;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.TestFiles;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.offer.pages.OfferFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

import java.nio.file.Path;
import java.util.List;

/** Choosing a file, or just inviting somebody, from the first screen. */
public class HomeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.HOM_UI_001, module = "Home", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"home", "positive"},
            description = "A visitor chooses a file and gets an invitation that shows which file waits")
    @Test
    public void chosenFileOpensTheInvitation() {
        TestData testData = TestDataProvider.fromFile("HomeTest.json");

        LoggerUtils.positiveFlow("Choose a file");
        new HomeFlow().chooseFile(testData.getString("file_name"), testData.getInt("file_bytes"));
        new InviteFlow().verifyInvitationWithFile(testData.getString("file_name"), testData.getString("file_type"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_002, module = "Home", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"home", "positive"},
            description = "A visitor who wants to receive a file can invite the other person first")
    @Test
    public void invitesWithoutAFile() {
        LoggerUtils.positiveFlow("Invite without a file");
        new HomeFlow().inviteWithoutFile();
        new InviteFlow().verifyInvitationWithoutFile();
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_004, module = "Home", type = "Positive", severity = "High", category = "Regression",
            tags = {"home", "positive"},
            description = "A file dropped anywhere on the page is taken, and the page stays open")
    @Test
    public void droppedFileOpensTheInvitation() {
        TestData testData = TestDataProvider.fromFile("HomeTest.json");

        LoggerUtils.positiveFlow("Drop a file");
        new HomeFlow().dropFile(testData.getString("file_name"), testData.getInt("file_bytes"));
        new InviteFlow().verifyInvitationWithFile(testData.getString("file_name"), testData.getString("file_type"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_005, module = "Home", type = "Positive", severity = "High", category = "Regression",
            tags = {"home", "positive"},
            description = "A file of exactly 50 MB is accepted")
    @Test
    public void largestFileIsAllowed() {
        TestData testData = TestDataProvider.fromFile("HomeTest.json");

        LoggerUtils.positiveFlow("Largest allowed file");
        new HomeFlow().chooseFile(testData.getString("file_name"), testData.getInt("file_bytes"));
        new InviteFlow().verifyInvitationWithFile(testData.getString("file_name"), testData.getString("file_type"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_006, module = "Home", type = "Positive", severity = "High", category = "Regression",
            tags = {"home", "positive"},
            description = "A very long, emoji or deceptive file name is shown cleaned and does not break the page")
    @Test
    public void oddNamesAreShownSafely() {
        TestData testData = TestDataProvider.fromFile("HomeTest.json");

        LoggerUtils.positiveFlow("Odd file names");
        HomeFlow homeFlow = new HomeFlow();
        InviteFlow inviteFlow = new InviteFlow();
        for (List<String> file : testData.getList("files", "name", "shown", "type")) {
            homeFlow.chooseFileNamed(file.get(0), testData.getInt("file_bytes"));
            inviteFlow.verifyInvitationWithFile(file.get(1), file.get(2));
            homeFlow.verifyNothingWiderThanPhone(testData.getInt("phone_width"), testData.getInt("phone_height"));
            inviteFlow.cancel();
        }
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_003, module = "Home", type = "Positive", severity = "High", category = "Regression",
            tags = {"home", "positive"},
            description = "A file that was turned down can be offered again")
    @Test
    public void sameFileCanBeChosenTwice() {
        TestData testData = TestDataProvider.fromFile("HomeTest.json");

        LoggerUtils.positiveFlow("Offer the same file twice");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        pairing.connect();

        OfferFlow offerFlow = new OfferFlow();
        try (TestFiles files = new TestFiles()) {
            Path file = files.create(testData.getString("file_name"), testData.getInt("file_bytes"));
            offerFlow.offer(file);
            joiner.run(() -> {
                offerFlow.verifyOffered(testData.getString("file_name"));
                offerFlow.refuse();
            });
            offerFlow.verifyTurnedDown(testData.getString("file_name"));

            offerFlow.offer(file);
            joiner.run(() -> offerFlow.verifyOffered(testData.getString("file_name")));
        }
    }
}
