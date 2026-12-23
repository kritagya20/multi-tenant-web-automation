package com.web.automation.portfolio_site_portfolio.ui.navigation.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

import java.util.List;

public class NavigationActions extends BaseActions<NavigationPage> {

    public NavigationActions() {
        super(NavigationPage::new);
    }

    public void clickNavLink(String label) {
        ElementActions.clickElement(page.navbar__nav_link(label), label + " navigation link");
    }

    public List<String> getNavLinkLabels() {
        return DriverManager.getDriver().findElements(page.navbar__nav_link).stream()
                .map(link -> link.getAttribute("textContent").trim())
                .toList();
    }

    public void openMenu() {
        ElementActions.clickBtn(page.navbar__hamburger_btn, "Menu");
    }

    public void closeMenu() {
        ElementActions.clickBtn(page.navbar__drawerClose_btn, "Close menu");
    }

    public void clickDrawerLink(String label) {
        ElementActions.clickElement(page.navbar__drawer_link(label), label + " menu link");
    }

    public void clickDrawerTheme() {
        ElementActions.clickBtn(page.navbar__drawerTheme_btn, "Menu theme button");
    }

    public void clickTopBarTheme() {
        ElementActions.clickBtn(page.navbar__mobileTheme_btn, "Top bar theme button");
    }

    public boolean isHamburgerShown() {
        return WaitFactory.waitFor(page.navbar__hamburger_btn, WaitType.PRESENCE).isDisplayed();
    }

    public boolean isHeaderPresentAndShown() {
        return DriverManager.getDriver().findElement(page.navbar__main_header).isDisplayed();
    }

    public boolean awaitDrawerOpen() {
        return WaitFactory.waitFor(page.navbar__menu_drawer, WaitType.VISIBLE).isDisplayed();
    }

    // The drawer slides out and leaves the page; true once it is gone
    public boolean awaitDrawerClosed() {
        try {
            return FluentWaitConfig.getWait(5).until(driver ->
                    driver.findElements(page.navbar__menu_drawer).isEmpty() ? Boolean.TRUE : null);
        } catch (TimeoutException e) {
            return false;
        }
    }

    public List<String> getDrawerLinkLabels() {
        return WaitFactory.waitForElements(page.navbar__drawer_link).stream()
                .map(link -> link.getAttribute("textContent").trim())
                .toList();
    }

    public List<String> getDrawerSocialHrefs() {
        return WaitFactory.waitForElements(page.navbar__drawerSocial_link).stream().map(l -> l.getAttribute("href")).toList();
    }

    public List<String> getDockSocialHrefs() {
        return DriverManager.getDriver().findElements(page.socials__dock_link).stream().map(l -> l.getAttribute("href")).toList();
    }

    public boolean isPageScrollLocked() {
        return Boolean.TRUE.equals(((org.openqa.selenium.JavascriptExecutor) DriverManager.getDriver()).executeScript(
                "return document.documentElement.style.overflow === 'hidden' && document.body.style.overflow === 'hidden';"));
    }

    public String getAppliedTheme() {
        return (String) ((org.openqa.selenium.JavascriptExecutor) DriverManager.getDriver())
                .executeScript("return document.documentElement.getAttribute('data-theme');");
    }

    // Waits for the header to finish sliding in or out; true when it ends in the expected state
    public boolean awaitHeaderShown(boolean shown) {
        try {
            return FluentWaitConfig.getWait(5).until(driver -> {
                WebElement header = driver.findElement(page.navbar__main_header);
                return header.isDisplayed() == shown ? Boolean.TRUE : null;
            });
        } catch (TimeoutException e) {
            return false;
        }
    }

    // The label of the link the navbar marks active, waiting for it to become the expected one
    public String awaitActiveNavLink(String expected) {
        try {
            return FluentWaitConfig.getWait(5).until(driver -> {
                String active = activeNavLinkLabel();
                return expected.equals(active) ? active : null;
            });
        } catch (TimeoutException e) {
            return activeNavLinkLabel();
        }
    }

    private String activeNavLinkLabel() {
        List<WebElement> active = DriverManager.getDriver().findElements(page.navbar__activeNav_link);
        return active.isEmpty() ? "" : active.get(0).getAttribute("textContent").trim();
    }
}
