package com.web.automation.droplink_web.ui.content;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.content.pages.ContentFlow;
import com.web.automation.droplink_web.ui.pairing.pages.PairingFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

import java.util.List;

/** What a visitor can read and follow on the page. */
public class ContentTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.CNT_UI_001, module = "Content", type = "Positive", severity = "High", category = "Regression",
            tags = {"content", "positive"},
            description = "Each menu button brings its section on screen")
    @Test
    public void menuScrollsToEverySection() {
        TestData testData = TestDataProvider.fromFile("ContentTest.json");

        LoggerUtils.positiveFlow("Menu");
        ContentFlow contentFlow = new ContentFlow();
        contentFlow.useScreen(testData.getInt("screen_width"), testData.getInt("screen_height"));
        for (String section : testData.getArray("sections")) {
            contentFlow.verifyMenuScrollsTo(section);
        }
    }

    @TestInfo(id = DroplinkTestIds.CNT_UI_002, module = "Content", type = "Positive", severity = "Low", category = "Regression",
            tags = {"content", "positive"},
            description = "The first answer is open, and a visitor can keep several open at once")
    @Test
    public void questionsOpenInPlace() {
        TestData testData = TestDataProvider.fromFile("ContentTest.json");

        LoggerUtils.positiveFlow("Questions");
        ContentFlow contentFlow = new ContentFlow();
        List<Integer> opened = testData.getArray("opened").stream().map(Integer::valueOf).toList();
        contentFlow.verifyFirstQuestionIsOpen(testData.getInt("questions"));
        contentFlow.openQuestions(opened);
        contentFlow.verifyAnswersShown(opened);
        contentFlow.verifyAnswersShown(List.of(0));
    }

    @TestInfo(id = DroplinkTestIds.CNT_UI_004, module = "Content", type = "Positive", severity = "High", category = "Regression",
            tags = {"content", "positive"},
            description = "Every link to another site is the right one and leaves the page open")
    @Test
    public void outsideLinksAreSafe() {
        TestData testData = TestDataProvider.fromFile("ContentTest.json");

        LoggerUtils.positiveFlow("Outside links");
        new ContentFlow().verifyLinks(testData.getObject("links").toMap(), testData.getString("target"), testData.getString("rel"));
    }

    @TestInfo(id = DroplinkTestIds.CNT_UI_003, module = "Content", type = "Positive", severity = "High", category = "Regression",
            tags = {"content", "positive"},
            description = "Connected people see nothing to scroll past, and can still read the questions without hanging up")
    @Test
    public void sessionShowsOnlyTheSession() {
        TestData testData = TestDataProvider.fromFile("ContentTest.json");

        LoggerUtils.positiveFlow("Questions during a session");
        ContentFlow contentFlow = new ContentFlow();
        contentFlow.verifyHomeSectionsShown(testData.getInt("home_sections"));

        PairingFlow pairing = new PairingFlow(creator(), openBrowser("joiner"));
        pairing.connect();
        contentFlow.verifyHomeSectionsShown(0);
        contentFlow.verifyQuestionsOpenInDialog(testData.getString("dialog_title"));
        pairing.verifyConnectedAndChecked();
    }
}
