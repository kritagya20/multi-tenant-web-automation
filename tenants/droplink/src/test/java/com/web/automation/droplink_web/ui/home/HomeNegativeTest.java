package com.web.automation.droplink_web.ui.home;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** What cannot be sent is refused at once, before any server is contacted. */
public class HomeNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.HOM_UI_101, module = "Home", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"home", "negative"},
            description = "Is a person told why an empty file or a folder cannot be sent?")
    @Test
    public void emptyFileIsRefused() {
        TestData testData = TestDataProvider.fromFile("HomeNegativeTest.json");

        LoggerUtils.negativeFlow("Empty file");
        HomeFlow homeFlow = new HomeFlow();
        homeFlow.chooseFile(testData.getString("file_name"), testData.getInt("file_bytes"));
        homeFlow.verifyRefused(testData.getString("problem"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_102, module = "Home", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"home", "negative"},
            description = "Is a file that is too large refused before anybody waits for it?")
    @Test
    public void oneByteTooManyIsRefused() {
        TestData testData = TestDataProvider.fromFile("HomeNegativeTest.json");

        LoggerUtils.negativeFlow("File over the limit");
        HomeFlow homeFlow = new HomeFlow();
        homeFlow.chooseFile(testData.getString("file_name"), testData.getInt("file_bytes"));
        homeFlow.verifyRefused(testData.getString("problem"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_103, module = "Home", type = "Negative", severity = "High", category = "Regression",
            tags = {"home", "negative"},
            description = "Is a person told how to send several files?")
    @Test
    public void twoFilesAtOnceAreRefused() {
        TestData testData = TestDataProvider.fromFile("HomeNegativeTest.json");

        LoggerUtils.negativeFlow("Two files at once");
        HomeFlow homeFlow = new HomeFlow();
        homeFlow.dropFiles(testData.getArray("file_names"), testData.getInt("file_bytes"));
        homeFlow.verifyRefused(testData.getString("problem"));
    }

    @TestInfo(id = DroplinkTestIds.HOM_UI_104, module = "Home", type = "Negative", severity = "Low", category = "Regression",
            tags = {"home", "negative"},
            description = "Does text dragged by accident leave the page as it was?")
    @Test
    public void draggedTextIsIgnored() {
        TestData testData = TestDataProvider.fromFile("HomeNegativeTest.json");

        LoggerUtils.negativeFlow("Dragged text");
        new HomeFlow().verifyDroppedTextIsIgnored(testData.getString("text"));
    }
}
