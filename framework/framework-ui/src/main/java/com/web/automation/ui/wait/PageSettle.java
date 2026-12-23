package com.web.automation.ui.wait;

import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;

/**
 * Waits until the page has stopped moving: no finite CSS or Web Animation is running, and the inline opacity and
 * transform of the elements in a scope (where script-driven animation libraries write each frame) are the same on two
 * reads. For checks that measure what is drawn (contrast, positions, screenshots): text caught mid-fade has a colour
 * the visitor never sees once it has settled.
 *
 * <p>Endless animations (a pulsing dot, a spinner) are ignored, so a page with one still settles. An animation that
 * never stops writing inline styles keeps the wait running until its timeout.</p>
 */
public final class PageSettle {

    private static final long INTERVAL_MILLIS = 250;

    // Returns a fingerprint of what is still moving, or "" when nothing finite is running and inline styles are read
    private static final String SNAPSHOT =
            "var scope = document.querySelector(arguments[0]) || document.body;"
                    + "var running = document.getAnimations().filter(function (a) {"
                    + "  var t = a.effect && a.effect.getComputedTiming ? a.effect.getComputedTiming() : null;"
                    + "  return a.playState === 'running' && t && t.iterations !== Infinity;"
                    + "}).length;"
                    + "var styles = Array.from(scope.querySelectorAll('*')).filter(function (e) {"
                    + "  return e.style && (e.style.opacity !== '' || e.style.transform !== '');"
                    + "}).map(function (e) { return e.style.opacity + '|' + e.style.transform; }).join(';');"
                    + "return running + '#' + styles;";

    private PageSettle() {
    }

    /**
     * Waits until the elements under {@code scopeCss} (the whole body when it matches nothing) have stopped moving.
     * Returns false when they still move after {@code timeoutSeconds}, so the caller decides whether to go on.
     */
    public static boolean awaitStill(String scopeCss, int timeoutSeconds) {
        String[] previous = {null};
        try {
            return FluentWaitConfig.getWait(timeoutSeconds, INTERVAL_MILLIS).until(driver -> {
                String now = (String) ((JavascriptExecutor) DriverManager.getDriver()).executeScript(SNAPSHOT, scopeCss);
                boolean still = now.startsWith("0#") && now.equals(previous[0]);
                previous[0] = now;
                return still ? Boolean.TRUE : null;
            });
        } catch (TimeoutException e) {
            return false;
        }
    }
}
