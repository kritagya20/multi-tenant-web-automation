package com.web.automation.droplink_web.ui.theme;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.droplink_web.constants.DroplinkTestIds;
import com.web.automation.droplink_web.helpers.DroplinkBrowserSetup;
import com.web.automation.droplink_web.ui.theme.pages.ThemeFlow;
import com.web.automation.ui.browser.DevicePreferences.ColorScheme;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/** The light and dark button. Every test starts on a light device with nothing remembered. */
public class ThemeTest extends DroplinkBrowserSetup {

    @TestInfo(id = DroplinkTestIds.THM_UI_001, module = "Theme", type = "Positive", severity = "High", category = "Regression",
            tags = {"theme", "positive"},
            description = "A visitor switches between light and dark with the mouse or the keyboard")
    @Test
    public void buttonSwitchesTheTheme() {
        LoggerUtils.positiveFlow("Theme button");
        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.setDevice(ColorScheme.LIGHT);
        themeFlow.verifyButtonWorksByMouseAndKeyboard();
    }

    @TestInfo(id = DroplinkTestIds.THM_UI_002, module = "Theme", type = "Positive", severity = "High", category = "Regression",
            tags = {"theme", "positive"},
            description = "The chosen theme is still there at the next visit")
    @Test
    public void choiceSurvivesAReload() {
        LoggerUtils.positiveFlow("Theme after a reload");
        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.setDevice(ColorScheme.LIGHT);
        themeFlow.pressButton();
        themeFlow.reload();
        themeFlow.verifyChosen(true);
        themeFlow.verifyRemembered("dark");
    }

    @TestInfo(id = DroplinkTestIds.THM_UI_003, module = "Theme", type = "Positive", severity = "Low", category = "Regression",
            tags = {"theme", "positive"},
            description = "A visitor who switches back gets the device's own setting, also when that changes later")
    @Test
    public void pageFollowsTheDeviceAgain() {
        LoggerUtils.positiveFlow("Back to the device setting");
        ThemeFlow themeFlow = new ThemeFlow();
        themeFlow.setDevice(ColorScheme.LIGHT);
        themeFlow.pressButton();
        themeFlow.verifyChosen(true);
        themeFlow.pressButton();
        themeFlow.verifyFollowsDevice(false);
        themeFlow.verifyNothingRemembered();

        themeFlow.setDevice(ColorScheme.DARK);
        themeFlow.verifyFollowsDevice(true);
    }
}
