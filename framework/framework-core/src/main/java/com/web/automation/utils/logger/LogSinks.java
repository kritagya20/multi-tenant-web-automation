package com.web.automation.utils.logger;

import java.util.Objects;

/** Holds the {@link LogSink} that {@link LoggerUtils} uses for the whole JVM. */
public final class LogSinks {

    /** Writes nothing to the report or the JSON model; the console log is unaffected. */
    public static final LogSink NONE = new LogSink() {
        @Override
        public void report(LogLevel level, String html) {
        }

        @Override
        public void step(String message, String status) {
        }
    };

    private static volatile LogSink current = ReportLogSink.INSTANCE;

    private LogSinks() {
    }

    public static LogSink current() {
        return current;
    }

    // Replaces the sink for every thread
    public static void use(LogSink sink) {
        current = Objects.requireNonNull(sink, "sink");
    }

    // Restores the default report sink
    public static void reset() {
        current = ReportLogSink.INSTANCE;
    }
}