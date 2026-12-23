package com.web.automation.utils.wait;

import java.util.concurrent.TimeUnit;

/**
 * The framework's single blocking pause, used between attempts of an explicit poll or retry.
 * Tests and flows must not pause directly (AGENTS.md section 4, rule 5); they use {@link Poll} or an explicit wait instead.
 * An interruption is restored on the thread and reported as an exception, so a cancelled run stops instead of continuing.
 */
public final class Pause {

    private Pause() {
    }

    // Blocks the calling thread for the given milliseconds; 0 or less returns at once
    public static void millis(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while pausing", e);
        }
    }

    // Blocks the calling thread for the given seconds
    public static void seconds(long seconds) {
        millis(TimeUnit.SECONDS.toMillis(seconds));
    }
}
