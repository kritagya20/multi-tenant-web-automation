package com.web.automation.droplink_web.api.health;

import com.web.automation.api.auth.ApiAuthProvider;
import com.web.automation.api.client.RestApiClient;
import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.health.pages.HealthApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The health page can be read and nothing more. */
public class HealthApiNegativeTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.HLT_AP_101, module = "Health", type = "Negative", severity = "Medium", category = "Regression",
            tags = {"health", "negative"},
            description = "Does the health page refuse anything but reading?")
    @Test
    public void onlyGetIsAnswered() {
        TestData testData = TestDataProvider.fromFile("HealthApiNegativeTest.json");
        HealthApiFlow flow = new HealthApiFlow(RestApiClient.forCurrentRun(ApiAuthProvider.NONE));

        LoggerUtils.negativeFlow("Writing to the health page");
        for (String method : testData.getArray("methods")) {
            flow.verifyMethodIsRefused(method, testData.getInt("status"));
        }
    }
}
