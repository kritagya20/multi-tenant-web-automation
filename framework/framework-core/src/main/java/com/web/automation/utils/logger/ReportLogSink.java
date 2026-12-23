package com.web.automation.utils.logger;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.web.automation.reporting.extent.ExtentReportListener;
import com.web.automation.reporting.json.ThreadEventCollector;
import com.web.automation.reporting.json.models.StepModel;
import com.web.automation.reporting.json.models.TestModel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Instant;

/** The default {@link LogSink}: the Extent node and the JSON model of the calling thread's test, when one is active. */
public final class ReportLogSink implements LogSink {

    public static final ReportLogSink INSTANCE = new ReportLogSink();

    private static final Logger LOG = LogManager.getLogger(ReportLogSink.class);

    private ReportLogSink() {
    }

    @Override
    public void report(LogLevel level, String html) {
        ExtentTest node = ExtentReportListener.getCurrentTestNode();
        if (node != null) {
            node.log(status(level), html);
        } else {
            LOG.debug("[ExtentLog-SKIPPED] ExtentTest not set for thread: " + Thread.currentThread().getName());
        }
    }

    @Override
    public void step(String message, String status) {
        TestModel model = ThreadEventCollector.get();
        if (model != null) {
            StepModel step = new StepModel();
            step.name = message;
            step.status = status;
            step.timestamp = Instant.now();
            step.thread = Thread.currentThread().getName();
            model.steps.add(step);
        }
    }

    private static Status status(LogLevel level) {
        switch (level) {
            case WARNING:
                return Status.WARNING;
            case FAIL:
                return Status.FAIL;
            case PASS:
                return Status.PASS;
            default:
                return Status.INFO;
        }
    }
}