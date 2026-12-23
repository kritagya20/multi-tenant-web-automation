package com.web.automation.utils.logger;

import com.aventstack.extentreports.Status;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// Logs messages to Log4j and, through the current LogSink, to the Extent report and the JSON run model. Thread-safe.
public class LoggerUtils {

    private LoggerUtils() {}

    private static final Logger logger = LogManager.getLogger(LoggerUtils.class);

    // Report copy of a line, through the current LogSink
    private static void logToExtent(Status status, String message) {
        LogSinks.current().report(level(status), message);
    }

    // JSON step copy of a line, through the current LogSink
    private static void pushStep(String message, String stepStatus) {
        LogSinks.current().step(message, stepStatus);
    }

    private static LogLevel level(Status status) {
        switch (status) {
            case WARNING:
                return LogLevel.WARNING;
            case FAIL:
                return LogLevel.FAIL;
            case PASS:
                return LogLevel.PASS;
            default:
                return LogLevel.INFO;
        }
    }

    public static void info(String message) {
        logger.info(message);
        logToExtent(Status.INFO, message);
        pushStep(message, "INFO");
    }

    // A titled block of untrusted text (payloads, headers, response bodies): console gets title and body, the report an
    // escaped preformatted block, the JSON step only the title (bodies would bloat the run model)
    public static void infoBlock(String title, String body) {
        String text = body == null ? "" : body;
        logger.info(title + (text.isEmpty() ? "" : System.lineSeparator() + text));
        String html = "<b>" + HtmlEscaper.escape(title) + "</b>"
                + (text.isEmpty() ? "" : "<pre style='white-space: pre-wrap; margin: 4px 0;'>" + HtmlEscaper.escape(text) + "</pre>");
        logToExtent(Status.INFO, html);
        pushStep(title, "INFO");
    }

    public static void warn(String message) {
        logger.warn(message);
        logToExtent(Status.WARNING, message);
        pushStep(message, "WARNING");
    }

    public static void error(String message) {
        logger.error(message);
        logToExtent(Status.FAIL, message);
        pushStep(message, "ERROR");
    }

    public static void debugger(String message) {
        RunContext run = RunContextHolder.currentOrNull();
        if (run != null && run.debugger()) {
            StackTraceElement caller = Thread.currentThread().getStackTrace()[2];
            String className = caller.getClassName();
            className = className.substring(className.lastIndexOf(".") + 1);

            String methodName = caller.getMethodName();
            int lineNumber = caller.getLineNumber();

            String logMessage = String.format("[%s -> %s():%d] %s", className, methodName, lineNumber, message);

            logger.info(logMessage);
            logToExtent(Status.INFO, "<span style='color: #008080; font-family: monospace;'>" + logMessage + "</span>");
            pushStep(logMessage, "DEBUG");
        }
    }

    public static void error(String message, Throwable throwable) {
        StringBuilder trace = new StringBuilder();

        for (StackTraceElement element : throwable.getStackTrace()) {
            String className = element.getClassName();

            // Skip Selenium / Java internals
            if (className.startsWith("java.") || className.startsWith("jdk.") || className.startsWith("org.openqa.selenium.")
                    || className.startsWith("org.testng.") || className.startsWith("sun.")) {
                continue;
            }

            trace.append("\n -> ").append(className.substring(className.lastIndexOf('.') + 1))
                    .append(".").append(element.getMethodName()).append("():").append(element.getLineNumber());

            if (trace.toString().split("\n").length > 5) {
                break;
            }
        }

        logger.error(message, throwable);
        logToExtent(Status.FAIL, message + "<br>" + trace.toString().replace("\n", "<br>"));
        pushStep(message, "ERROR");
        throw new RuntimeException(throwable);
    }

    public static void pass(String message) {
        logger.info("[PASS] " + message);
        logToExtent(Status.PASS, message);
        pushStep(message, "PASSED");
    }

    public static void positiveFlow(String message) {
        String formatted = message.toUpperCase();
        logger.info("\u001B[32;1m" + formatted + "\u001B[0m");
        String html = "<div style='color: green; font-weight: bold; text-transform: uppercase;'>" + formatted + "</div>";
        logToExtent(Status.INFO, html);
        pushStep(message, "FLOW_POS");
    }

    public static void negativeFlow(String message) {
        String formatted = message.toUpperCase();
        logger.info("\u001B[31;1m" + formatted + "\u001B[0m");
        String html = "<div style='color: red; font-weight: bold; text-transform: uppercase;'>" + formatted + "</div>";
        logToExtent(Status.INFO, html);
        pushStep(message, "FLOW_NEG");
    }

    public static void bold(String message) {
        String formatted = message.toUpperCase();
        logger.info("\u001B[1m" + formatted + "\u001B[0m");
        String html = "<div style='font-weight: bold; text-transform: uppercase;'>" + formatted + "</div>";
        logToExtent(Status.INFO, html);
        pushStep(message, "FLOW");
    }
}
