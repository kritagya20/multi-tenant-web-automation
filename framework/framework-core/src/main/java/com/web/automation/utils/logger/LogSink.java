package com.web.automation.utils.logger;

/**
 * Where {@link LoggerUtils} sends the per-test copy of each log line (the console log is always written).
 * The default writes to the Extent HTML report and the JSON run model; a run can replace it, for example with
 * {@link LogSinks#NONE} for high-volume load runs where per-step report entries would cost too much.
 * Implementations must be thread-safe and must not throw.
 */
public interface LogSink {

    // A line for the HTML report of the calling thread's test; html may contain markup
    void report(LogLevel level, String html);

    // A step for the JSON run model of the calling thread's test; status is INFO, WARNING, FAILED or PASSED
    void step(String message, String status);
}