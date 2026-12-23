package com.web.automation.droplink_web.ui.line;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.line.pages.LineFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** What both people are told about the line between them. */
public class LineTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.LIN_UI_001, module = "Line", type = "Positive", severity = "Critical", category = "Smoke",
            tags = {"line", "positive"},
            description = "People who used the link are told that nobody is in between")
    @Test
    public void linkGivesACheckedLine() {
        LoggerUtils.positiveFlow("Connect by link");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.askByLink(pairing.invite());
        pairing.approve();
        pairing.verifyConnectedAndChecked();
    }

    @TestInfo(id = DroplinkTestIds.LIN_UI_002, module = "Line", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"line", "positive"},
            description = "People who used a typed code are told that the line could not be checked")
    @Test
    public void typedCodeSaysNotChecked() {
        LoggerUtils.positiveFlow("Connect by code");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.askByTyping(pairing.invite().shownCode());
        pairing.approve();
        pairing.verifyConnectedButNotChecked();
    }

    @TestInfo(id = DroplinkTestIds.LIN_UI_003, module = "Line", type = "Positive", severity = "Low", category = "Regression",
            tags = {"line", "positive"},
            description = "A person who wonders what the line status means can read it and close it again")
    @Test
    public void lineExplainsItself() {
        LoggerUtils.positiveFlow("Read about the line");
        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.connect();
        new LineFlow().verifyExplanationOpensAndCloses();
    }
}
