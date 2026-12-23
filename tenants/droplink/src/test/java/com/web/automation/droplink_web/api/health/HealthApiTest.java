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

/** The server says it is up and nothing about itself. */
public class HealthApiTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.HLT_AP_001, module = "Health", type = "Positive", severity = "High", category = "Sanity",
            tags = {"health", "positive"},
            description = "The server is up and gives away nothing about itself")
    @Test
    public void healthSaysOnlyOk() {
        TestData testData = TestDataProvider.fromFile("HealthApiTest.json");

        LoggerUtils.positiveFlow("Health check");
        new HealthApiFlow(RestApiClient.forCurrentRun(ApiAuthProvider.NONE)).verifyHealth(testData.getInt("status"), testData.getString("body"));
    }
}
