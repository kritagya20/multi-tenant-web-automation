package com.web.automation.utils.wait;

import com.web.automation.utils.logger.LoggerUtils;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Polls a value until a condition holds — the single reusable primitive for waiting on ASYNCHRONOUS backend
 * state that the UI does not expose (e.g. an order moving PLACED -> SHIPPED via a background job, or a
 * scheduled task writing fresh rows). Replaces hand-written
 * {@code for (attempt...) { fetch; if ok break; pause; }} loops so every poll logs the same way:
 * <pre>
 * Waiting for &lt;label&gt; (attempt 1/6, last=ON_HOLD)
 * &lt;label&gt; reached after 3 attempt(s): SHIPPED
 * </pre>
 * Never throws on timeout — returns the LAST observed value so the caller asserts it with {@code Verify} /
 * {@code DbAssertions} (one assertion vocabulary). Static utility; never instantiate.
 */
public final class Poll {

    private Poll() {
    }

    /**
     * @param label           what is being waited for (used in the log lines)
     * @param supplier        fetches the current value (e.g. a DB read); may return null
     * @param done            condition that ends the wait (receives the fetched value, may be null)
     * @param attempts        maximum number of fetches (&gt;= 1)
     * @param intervalSeconds pause between fetches
     * @return the last fetched value (satisfying {@code done}, or the final value on timeout)
     */
    public static <T> T until(String label, Supplier<T> supplier, Predicate<T> done, int attempts, long intervalSeconds) {
        T value = supplier.get();
        for (int attempt = 1; attempt <= attempts; attempt++) {
            if (done.test(value)) {
                LoggerUtils.info(label + " reached after " + attempt + " attempt(s): " + value);
                return value;
            }
            if (attempt == attempts) {
                break;
            }
            LoggerUtils.info("Waiting for " + label + " (attempt " + attempt + "/" + attempts + ", last=" + value + ")");
            Pause.seconds(intervalSeconds);
            value = supplier.get();
        }
        LoggerUtils.warn(label + " NOT reached after " + attempts + " attempt(s); last=" + value);
        return value;
    }
}
