package com.web.automation.droplink_web.ui.security;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.helpers.TestFiles;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.offer.pages.OfferFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.droplink_web.ui.security.pages.SecurityFlow;
import com.web.automation.ui.driver.BrowserSession;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** What the page and a session give away, and whom they contact. publicCodeHoldsNoSurprises runs live only: it is about what was published. */
public class SecurityTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.SEC_UI_006, module = "Security", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"security", "positive"},
            description = "Reading the home page tells nobody else about the visit")
    @Test
    public void homeContactsOnlyTheSite() {
        LoggerUtils.positiveFlow("Contacts of the home page");
        new SecurityFlow().verifyOnlyTheSiteIsContacted();
    }

    @TestInfo(id = DroplinkTestIds.SEC_UI_005, module = "Security", type = "Positive", severity = "High", category = "Regression",
            tags = {"security", "positive"},
            description = "The published code names only known addresses, and its source map is not published")
    @Test
    public void publicCodeHoldsNoSurprises() {
        TestData testData = TestDataProvider.fromFile("SecurityTest.json");

        LoggerUtils.positiveFlow("Published code");
        SecurityFlow securityFlow = new SecurityFlow();
        String codeAddress = securityFlow.openPublicCode();
        securityFlow.verifyCodeNamesOnly(testData.getArray("origins"));
        securityFlow.verifySourceMapIsNotPublished(codeAddress);
    }

    @TestInfo(id = DroplinkTestIds.SEC_UI_002, module = "Security", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"security", "positive"},
            description = "A file goes from one device to the other without our server seeing it, its name or the secret")
    @Test
    public void serverLearnsNeitherSecretNorFile() {
        TestData testData = TestDataProvider.fromFile("SecurityTest.json");

        LoggerUtils.positiveFlow("Messages of a whole session");
        BrowserSession joiner = openBrowser("joiner");
        PairingFlow pairing = new PairingFlow(creator(), joiner);
        OfferFlow offerFlow = new OfferFlow();
        try (TestFiles files = new TestFiles()) {
            new HomeFlow().chooseFile(files.create(testData.getString("file_name"), testData.getInt("file_bytes")));
            InviteLink link = new InviteFlow().copyLink();
            pairing.askByLink(link);
            pairing.approve();
            joiner.run(() -> {
                offerFlow.verifyOffered(testData.getString("file_name"));
                offerFlow.accept();
                offerFlow.verifyReceived();
            });
            offerFlow.verifyDelivered();
            pairing.onBoth(() -> new SecurityFlow().verifyServerLearnedNothing(link, testData.getString("file_name"), testData.getInt("file_bytes")));
        }
    }

    @TestInfo(id = DroplinkTestIds.SEC_UI_003, module = "Security", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"security", "positive"},
            description = "During a session nobody but our own server learns about it")
    @Test
    public void sessionContactsOnlyOurServer() {
        LoggerUtils.positiveFlow("Contacts of a session");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.connect();
        pairing.onBoth(() -> new SecurityFlow().verifyOnlyTheSiteAndItsServerAreContacted());
    }

    @TestInfo(id = DroplinkTestIds.SEC_UI_004, module = "Security", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"security", "positive"},
            description = "The next person at this computer finds nothing about the session")
    @Test
    public void nothingIsKeptInTheBrowser() {
        TestData testData = TestDataProvider.fromFile("SecurityTest.json");

        LoggerUtils.positiveFlow("Traces of a session");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.connect();
        pairing.onBoth(() -> new SecurityFlow().verifyNothingIsKept(testData.getArray("allowed")));
    }
}
