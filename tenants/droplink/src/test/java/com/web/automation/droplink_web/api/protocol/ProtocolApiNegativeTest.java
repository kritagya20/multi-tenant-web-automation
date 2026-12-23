package com.web.automation.droplink_web.api.protocol;

import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.protocol.pages.ProtocolApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.constants.ServerErrors;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

import java.util.List;

/** The server refuses everything that is not exactly a message it knows, and closes the connection. */
public class ProtocolApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.PRO_AP_101, module = "Protocol", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"protocol", "negative", "security"},
            description = "Can someone get anywhere by sending the server broken messages?")
    @Test
    public void brokenMessagesAreRefused() {
        TestData testData = TestDataProvider.fromFile("ProtocolApiNegativeTest.json");
        ProtocolApiFlow flow = new ProtocolApiFlow(SignallingServer.forCurrentRun());

        for (List<String> message : testData.getList("messages", "kind", "text")) {
            LoggerUtils.negativeFlow("Broken message: " + message.get(0));
            flow.verifyTextIsRefused(message.get(1), ServerErrors.BAD_MESSAGE);
        }
        LoggerUtils.negativeFlow("Broken message: binary");
        flow.verifyBinaryIsRefused(testData.getString("binary_content"));
    }

    @TestInfo(id = DroplinkTestIds.PRO_AP_102, module = "Protocol", type = "Negative", severity = "High", category = "Regression",
            tags = {"protocol", "negative"},
            description = "Is an out-of-date page, or a message at the wrong moment, told apart from a broken message?")
    @Test
    public void wrongVersionAndWrongStepAreRefused() {
        TestData testData = TestDataProvider.fromFile("ProtocolApiNegativeTest.json");
        ProtocolApiFlow flow = new ProtocolApiFlow(SignallingServer.forCurrentRun());

        LoggerUtils.negativeFlow("Wrong version");
        flow.verifyTextIsRefused(testData.getString("wrong_version"), ServerErrors.WRONG_VERSION);
        LoggerUtils.negativeFlow("Message at the wrong step");
        flow.verifyTextIsRefused(testData.getString("wrong_step"), ServerErrors.WRONG_STEP);
    }

    @TestInfo(id = DroplinkTestIds.PRO_AP_103, module = "Protocol", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"protocol", "negative", "security"},
            description = "Can someone fill the server's memory with one huge message?")
    @Test
    public void tooLargeMessageClosesTheConnection() {
        TestData testData = TestDataProvider.fromFile("ProtocolApiNegativeTest.json");

        LoggerUtils.negativeFlow("Too large message");
        new ProtocolApiFlow(SignallingServer.forCurrentRun()).verifyTooLargeMessageCloses(testData.getInt("code_length"));
    }
}
