package com.web.automation.droplink_web.ui.theme.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;

import java.util.List;

public class ThemeActions extends BaseActions<ThemePage> {

    // Where the page keeps the visitor's choice
    private static final String STORAGE_KEY = "droplink-theme";

    private static final String BLOCK_STORAGE =
            "Object.defineProperty(window, 'localStorage', { get: function () {" +
            "  throw new DOMException('Access is denied for this document.', 'SecurityError'); } });";

    public ThemeActions() {
        super(ThemePage::new);
    }

    public void clickThemeButton() {
        ElementActions.clickBtn(page.header__theme_btn, "Theme button");
    }

    public void pressThemeButton(Keys key) {
        WaitFactory.waitFor(page.header__theme_btn, WaitType.VISIBLE).sendKeys(key);
    }

    // Whether the button says that the page is dark, waiting for the expected answer
    public boolean awaitDark(boolean dark) {
        try {
            return FluentWaitConfig.getWait(5).until(driver -> isDark() == dark ? Boolean.TRUE : null) ? dark : !dark;
        } catch (TimeoutException e) {
            return !dark;
        }
    }

    // What the page chose: light, dark, or auto when it follows the device
    public String getChosenTheme() {
        return (String) js().executeScript("return document.documentElement.dataset.theme;");
    }

    // The colours of the browser's own bars around the page, one for light and one for dark devices
    @SuppressWarnings("unchecked")
    public List<String> getBarColours() {
        return (List<String>) js().executeScript(
                "return Array.from(document.querySelectorAll('meta[name=\"theme-color\"]')).map(function (m) { return m.content; });");
    }

    public String getBackground() {
        return (String) js().executeScript("return getComputedStyle(document.body).backgroundColor;");
    }

    public String getStoredTheme() {
        return (String) js().executeScript("return window.localStorage.getItem(arguments[0]);", STORAGE_KEY);
    }

    // As in a browser that forbids sites to store anything; applies from the next load
    public void blockStorage() {
        BrowserActions.runBeforeEveryPageLoad(BLOCK_STORAGE);
    }

    public boolean isStorageBlocked() {
        return Boolean.TRUE.equals(js().executeScript("try { window.localStorage; return false; } catch (e) { return true; }"));
    }

    public void reloadPage() {
        BrowserActions.refreshBrowser();
    }

    private boolean isDark() {
        return "true".equals(WaitFactory.waitFor(page.header__theme_btn, WaitType.VISIBLE).getAttribute("aria-checked"));
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
