package com.web.automation.portfolio_site_portfolio.ui.accessibility.pages;

import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;

public class AccessibilityActions extends BaseActions<AccessibilityPage> {

    public AccessibilityActions() {
        super(AccessibilityPage::new);
    }

    // Moves keyboard focus to the first card's dossier button and presses Enter, as a keyboard user opens it
    public void openFirstDossierWithKeyboard() {
        WebElement button = WaitFactory.waitFor(page.experience__details_btn, WaitType.CLICKABLE);
        js().executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'}); arguments[0].focus();", button);
        new Actions(DriverManager.getDriver()).sendKeys(Keys.ENTER).perform();
    }

    public void pressEscape() {
        new Actions(DriverManager.getDriver()).sendKeys(Keys.ESCAPE).perform();
    }

    // The dossier and the menu drawer fade and scale in; scan or read them only once fully shown
    public boolean awaitDossierShown() {
        return awaitFullyShown(page.experience__dossier_modal);
    }

    public boolean awaitDrawerShown() {
        return awaitFullyShown(page.navbar__menu_drawer);
    }

    public boolean awaitDossierClosed() {
        try {
            return FluentWaitConfig.getWait(5).until(d -> d.findElements(page.experience__dossier_modal).isEmpty() ? Boolean.TRUE : null);
        } catch (TimeoutException e) {
            return false;
        }
    }

    public boolean isFocusInsideDossier() {
        WebElement dossier = WaitFactory.waitFor(page.experience__dossier_modal, WaitType.PRESENCE);
        return Boolean.TRUE.equals(js().executeScript("return arguments[0].contains(document.activeElement);", dossier));
    }

    // True when keyboard focus is on the first card's dossier button (where the visitor was before opening it)
    public boolean isFocusOnFirstDossierButton() {
        WebElement button = WaitFactory.waitFor(page.experience__details_btn, WaitType.PRESENCE);
        return Boolean.TRUE.equals(js().executeScript("return document.activeElement === arguments[0];", button));
    }

    public String getDossierAttribute(String name) {
        return WaitFactory.waitFor(page.experience__dossier_modal, WaitType.PRESENCE).getAttribute(name);
    }

    // Fully opaque (itself and every ancestor) and no longer moving: the same box on two reads 200 ms apart
    private boolean awaitFullyShown(By locator) {
        WebElement element = WaitFactory.waitFor(locator, WaitType.VISIBLE);
        String[] lastBox = {""};
        try {
            return FluentWaitConfig.getWait(5).until(d -> {
                String box = (String) js().executeScript(
                        "var el = arguments[0], r = el.getBoundingClientRect();"
                                + "for (var e = el; e && e.nodeType === 1; e = e.parentElement) {"
                                + "  if (getComputedStyle(e).opacity !== '1') return 'fading';"
                                + "}"
                                + "return [r.x, r.y, r.width, r.height].map(Math.round).join(',');", element);
                boolean settled = !"fading".equals(box) && box.equals(lastBox[0]);
                lastBox[0] = box;
                return settled ? Boolean.TRUE : null;
            });
        } catch (TimeoutException e) {
            return false;
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
