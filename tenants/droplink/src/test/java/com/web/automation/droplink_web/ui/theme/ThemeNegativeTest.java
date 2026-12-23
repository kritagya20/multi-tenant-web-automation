package com.web.automation.droplink_web.ui.theme;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.theme.pages.ThemeFlow;
import com.web.automation.ui.browser.DevicePreferences.ColorScheme;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The theme in a browser that forbids sites to store anything. */
public class ThemeNegativeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.THM_UI_101, module = "Theme", type = "Negative", severity = "Low", category = "Regression",
            tags = {"theme", "negative"},
            description = "Does the button still work for a visitor whose browser blocks storage?")
    @Test
    public void buttonWorksWithoutStorage() {
        LoggerUtils.negativeFlow("Theme with storage blocked");
        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.setDevice(ColorScheme.LIGHT);
        themeFlow.visitWithStorageBlocked();
        themeFlow.pressButton();
        themeFlow.verifyChosen(true);

        themeFlow.reload();
        themeFlow.verifyFollowsDevice(false);
    }
}
