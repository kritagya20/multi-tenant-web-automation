package com.web.automation.api.capture;

import com.web.automation.utils.logger.LoggerUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Every {@link ApiCall} of the run: per thread for the running test's report entry, and suite-wide for the API workbook.
 * The suite-wide list is capped at {@link #MAX_SUITE_CALLS} so a long run cannot exhaust memory; calls beyond it are
 * still logged and still attached to their test, only left out of the workbook. Thread-safe.
 */
public final class ApiCallLog {

    public static final int MAX_SUITE_CALLS = 20_000;

    private static final ThreadLocal<List<ApiCall>> THREAD_CALLS = ThreadLocal.withInitial(ArrayList::new);
    private static final ConcurrentLinkedQueue<ApiCall> SUITE_CALLS = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger SUITE_SIZE = new AtomicInteger();
    private static final AtomicBoolean CAP_WARNED = new AtomicBoolean();

    private ApiCallLog() {
    }

    public static void record(ApiCall call) {
        THREAD_CALLS.get().add(call);
        if (SUITE_SIZE.incrementAndGet() <= MAX_SUITE_CALLS) {
            SUITE_CALLS.add(call);
        } else if (CAP_WARNED.compareAndSet(false, true)) {
            LoggerUtils.warn("More than " + MAX_SUITE_CALLS + " API calls in this run; later calls are left out of the API workbook.");
        }
    }

    // Calls the calling thread made since its last clear, in call order
    public static List<ApiCall> currentThread() {
        return List.copyOf(THREAD_CALLS.get());
    }

    public static void clearCurrentThread() {
        THREAD_CALLS.remove();
    }

    // Every recorded call of the run, in completion order (at most MAX_SUITE_CALLS)
    public static List<ApiCall> suite() {
        return List.copyOf(SUITE_CALLS);
    }

    // Forgets every call; for the framework's own tests
    public static void reset() {
        SUITE_CALLS.clear();
        SUITE_SIZE.set(0);
        CAP_WARNED.set(false);
        THREAD_CALLS.remove();
    }
}
