package com.web.automation.portfolio_site_portfolio.helpers;

import com.web.automation.portfolio_site_portfolio.constants.PortfolioSection;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;

/**
 * Scrolling on the one-page site. Scrolls are instant (never smooth), so a check right after reads the final position.
 * Sections fade in once scrolled into view, so callers wait for visibility of what they read next.
 */
public final class PageScroll {

    private PageScroll() {
    }

    public static void toSection(PortfolioSection section) {
        WebElement element = WaitFactory.waitFor(By.id(section.elementId()), WaitType.PRESENCE);
        js().executeScript("arguments[0].scrollIntoView({block: 'start', behavior: 'instant'});", element);
    }

    // Scrolls each section to the top in page order, as a reader does, so content that appears on scroll is in place; ends at the top
    public static void throughEverySection() {
        for (PortfolioSection section : PortfolioSection.values()) {
            toSection(section);
            awaitSectionAtTop(section, 5);
        }
        toTop();
    }

    public static void toTop() {
        js().executeScript("window.scrollTo({top: 0, behavior: 'instant'});");
    }

    public static void down(int pixels) {
        js().executeScript("window.scrollBy({top: arguments[0], behavior: 'instant'});", pixels);
    }

    public static long scrollY() {
        return ((Number) js().executeScript("return window.scrollY;")).longValue();
    }

    // True when some part of the element is inside the viewport
    public static boolean isInViewport(By locator) {
        WebElement element = WaitFactory.waitFor(locator, WaitType.PRESENCE);
        return Boolean.TRUE.equals(js().executeScript(
                "var r = arguments[0].getBoundingClientRect();"
                        + "return r.bottom > 0 && r.top < window.innerHeight && r.height > 0;", element));
    }

    public static boolean awaitInViewport(By locator, int timeoutSeconds) {
        try {
            return FluentWaitConfig.getWait(timeoutSeconds).until(driver -> isInViewport(locator) ? Boolean.TRUE : null);
        } catch (org.openqa.selenium.TimeoutException e) {
            return false;
        }
    }

    // True when the section's top edge sits in the upper half of the viewport, which is where navigation leaves it
    public static boolean isSectionAtTop(PortfolioSection section) {
        return Boolean.TRUE.equals(js().executeScript(
                "var r = document.getElementById(arguments[0]).getBoundingClientRect();"
                        + "return r.top >= -1 && r.top < window.innerHeight / 2;", section.elementId()));
    }

    public static boolean awaitSectionAtTop(PortfolioSection section, int timeoutSeconds) {
        try {
            return FluentWaitConfig.getWait(timeoutSeconds).until(driver -> isSectionAtTop(section) ? Boolean.TRUE : null);
        } catch (org.openqa.selenium.TimeoutException e) {
            return false;
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
