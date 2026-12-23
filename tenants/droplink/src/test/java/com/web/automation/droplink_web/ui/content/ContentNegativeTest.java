package com.web.automation.droplink_web.ui.content;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.content.pages.ContentFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** What the page must not show. */
public class ContentNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.CNT_UI_101, module = "Content", type = "Negative", severity = "High", category = "Regression",
            tags = {"content", "negative"},
            description = "Does the page keep the maker's email address and phone number to itself?")
    @Test
    public void noPrivateContactDetails() {
        LoggerUtils.negativeFlow("Private contact details");
        new ContentFlow().verifyNoPrivateContactDetails();
    }
}
