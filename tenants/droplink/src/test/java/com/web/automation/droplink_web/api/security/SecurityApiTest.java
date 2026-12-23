package com.web.automation.droplink_web.api.security;

import com.web.automation.api.auth.ApiAuthProvider;
import com.web.automation.api.client.RestApiClient;
import com.web.automation.api.setup.ApiSetup;
import com.web.automation.core.annotation.TestInfo;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.droplink_web.api.security.pages.SecurityApiFlow;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The protection the browser is told to apply. Live only: the local preview server sends none of these headers. */
public class SecurityApiTest extends ApiSetup {

    @TestInfo(id = DroplinkTestIds.SEC_AP_001, module = "Security", type = "Positive", severity = "Critical", category = "Regression",
            tags = {"security", "positive"},
            description = "The browser is told to load nothing from elsewhere and to show the page in no other site")
    @Test
    public void securityHeadersAreSent() {
        TestData testData = TestDataProvider.fromFile("SecurityApiTest.json");

        LoggerUtils.positiveFlow("Security headers");
        new SecurityApiFlow(RestApiClient.forCurrentRun(ApiAuthProvider.NONE), RunContextHolder.current().config())
                .verifyHeaders(testData.getObject("headers").toMap());
    }
}
