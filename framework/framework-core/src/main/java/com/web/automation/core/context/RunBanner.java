package com.web.automation.core.context;

import com.web.automation.utils.logger.LoggerUtils;

/** Logs once per {@code <test>} block which system the run targets. Never prints configuration values. */
public final class RunBanner {

    private RunBanner() {
    }

    // Writes the identity line of the run
    public static void log(RunContext context) {
        LoggerUtils.info("Run context: " + context.identity().key() + " mode=" + context.identity().mode().lower()
                + " test='" + context.testName() + "'");
    }
}
