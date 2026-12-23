package com.web.automation.droplink_web.ui.security;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.security.pages.SecurityFlow;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** Attacks on the line itself. */
public class SecurityNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.SEC_UI_101, module = "Security", type = "Negative", severity = "Critical", category = "Regression",
            tags = {"security", "negative"},
            description = "Do Droplink's own attacks on a real connection still fail?")
    @Test
    public void attackPageIsGreen() {
        LoggerUtils.negativeFlow("Attack page");
        new SecurityFlow().verifyAttackPageIsGreen();
    }
}
