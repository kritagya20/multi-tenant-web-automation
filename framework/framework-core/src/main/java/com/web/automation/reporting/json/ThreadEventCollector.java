package com.web.automation.reporting.json;

import com.web.automation.reporting.json.models.TestModel;

import java.time.Instant;
import java.time.Duration;

/**
 * Thread-local container used by the test listener(s) to store per-thread TestModel.
 * FinalizeTest now only computes timings and leaves final status handling to the listener
 * (or to explicit register methods on RunAggregator). This prevents accidental
 * auto-passing when a test actually failed or the listener failed to fire.
 */
public class ThreadEventCollector {

    private ThreadEventCollector() {
    }
    private static final ThreadLocal<TestModel> tl = new ThreadLocal<>();

    public static void init(TestModel testModel) {
        tl.set(testModel);
        testModel.startTime = Instant.now();
    }

    public static TestModel get() {
        return tl.get();
    }

    /**
     * Finalize the per-thread TestModel: set endTime and duration and clear thread-local.
     * IMPORTANT: Do NOT set status to PASSED implicitly here — status should be set by the
     * TestNG listener hooks (onTestSuccess/onTestFailure/onTestSkipped) which call
     * RunAggregator.registerTestSuccess/registerTestFailure/registerTestSkipped.
     *
     * If status is still null after finalization, we'll mark it as UNKNOWN so reports
     * clearly surface that the test outcome was not recorded correctly.
     */
    public static void finalizeTest() {
        TestModel t = tl.get();
        if (t != null) {
            // compute timing
            t.endTime = Instant.now();
            t.durationMs = Duration.between(t.startTime, t.endTime).toMillis();

            // If no status was assigned by listeners, mark as UNKNOWN
            // EXCLUDED / SKIPPED / PASSED / FAILED must always be set explicitly
            if (t.status == null) {
                t.status = "UNKNOWN";
            }

            // remove thread-local to avoid leaks
            tl.remove();
        }
    }
}
