package com.web.automation.droplink_web.ui.line;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.constants.EndScreen;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.helpers.TestFiles;
import com.web.automation.droplink_web.ui.ended.pages.EndedFlow;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** A line on which somebody may listen is cut. */
public class LineNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.LIN_UI_101, module = "Line", type = "Negative", severity = "Critical", category = "Smoke",
            tags = {"line", "negative"},
            description = "Is everything stopped when the other device cannot prove that it has the link?")
    @Test
    public void wrongSecretStopsEverything() {
        TestData testData = TestDataProvider.fromFile("LineNegativeTest.json");

        LoggerUtils.negativeFlow("Join with a wrong secret");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        try (TestFiles files = new TestFiles()) {
            new HomeFlow().chooseFile(files.create(testData.getString("file_name"), testData.getInt("file_bytes")));
            InviteLink link = new InviteFlow().copyLink();
            pairing.askByLink(link.withWrongSecret());
            pairing.approve();
            pairing.onBoth(() -> new EndedFlow().verifyEnded(EndScreen.SOMEONE_IN_BETWEEN));
        }
    }
}
