package com.web.automation.reporting.json.models;

import java.time.Instant;

public class StepModel {
    public String name;
    public String status; // INFO, DEBUG, PASSED, FAILED, ERROR, WARNING, SKIPPED, FLOW/FLOW_POS/FLOW_NEG (milestone)
    public String details;
    public Instant timestamp;
    public String thread; // name of the thread that logged the step (for the log-line view and mapping to the log file)
}
