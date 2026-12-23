package com.web.automation.droplink_web.ui.theme.pages;

import com.web.automation.ui.browser.DevicePreferences.ColorScheme;
import com.web.automation.ui.browser.DevicePreferences;
import com.web.automation.utils.Verify;
import org.openqa.selenium.Keys;

import java.util.List;

/**
 * Light and dark. Until the visitor presses the button the page follows the device; pressing it back to what the device
 * uses anyway makes the page follow the device again.
 */
public class ThemeFlow {

    private static final String LIGHT = "light";
    private static final String DARK = "dark";
    private static final String FOLLOWS_DEVICE = "auto";
    private static final String LIGHT_BAR = "#ffcb2e";
    private static final String DARK_BAR = "#1b212b";

    private final ThemeActions actions;

    public ThemeFlow() {
        this.actions = new ThemeActions();
    }

    public void setDevice(ColorScheme scheme) {
        DevicePreferences.setColorScheme(scheme);
    }

    public void verifyButtonWorksByMouseAndKeyboard() {
        verifyFollowsDevice(false);
        String lightBackground = actions.getBackground();

        actions.clickThemeButton();
        verifyChosen(true);
        Verify.isFalse("The page looks the same in dark", lightBackground.equals(actions.getBackground()));

        actions.pressThemeButton(Keys.SPACE);
        verifyFollowsDevice(false);
        actions.pressThemeButton(Keys.ENTER);
        verifyChosen(true);
    }

    public void pressButton() {
        actions.clickThemeButton();
    }

    public void reload() {
        actions.reloadPage();
    }

    public void verifyChosen(boolean dark) {
        verifyButton(dark);
        Verify.equals("Theme of the page", dark ? DARK : LIGHT, actions.getChosenTheme());
        String bar = dark ? DARK_BAR : LIGHT_BAR;
        Verify.equals("Colours of the browser's bars", List.of(bar, bar).toString(), actions.getBarColours().toString());
    }

    public void verifyFollowsDevice(boolean dark) {
        verifyButton(dark);
        Verify.equals("Theme of the page", FOLLOWS_DEVICE, actions.getChosenTheme());
        Verify.equals("Colours of the browser's bars", List.of(LIGHT_BAR, DARK_BAR).toString(), actions.getBarColours().toString());
    }

    public void verifyRemembered(String theme) {
        Verify.equals("Theme kept for the next visit", theme, actions.getStoredTheme());
    }

    public void verifyNothingRemembered() {
        Verify.isTrue("No theme is kept for the next visit", actions.getStoredTheme() == null);
    }

    public void visitWithStorageBlocked() {
        actions.blockStorage();
        actions.reloadPage();
        Verify.isTrue("Storage is blocked in this browser", actions.isStorageBlocked());
    }

    private void verifyButton(boolean dark) {
        Verify.equals("Button says dark", String.valueOf(dark), String.valueOf(actions.awaitDark(dark)));
    }
}
