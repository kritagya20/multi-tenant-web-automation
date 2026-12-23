package com.web.automation.reporting.analytics;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;

/**
 * The response time (ms) above which a call counts as slow: {@code framework.slowApiThresholdMs} of the calling thread's
 * run (framework.yml sets it, an app.yml may override it, {@code -Dtaf.framework.slowApiThresholdMs} overrides both).
 */
public final class SlowApiThreshold {

    public static final String KEY = "framework.slowApiThresholdMs";

    // framework.yml's value, used only when no run is bound (a report written after the last <test> block ended)
    static final int WITHOUT_RUN_MS = 200;

    private SlowApiThreshold() {
    }

    public static int ms() {
        RunContext run = RunContextHolder.currentOrNull();
        return run == null ? WITHOUT_RUN_MS : run.config().requireInt(KEY);
    }
}
