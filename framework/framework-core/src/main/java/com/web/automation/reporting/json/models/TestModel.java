package com.web.automation.reporting.json.models;

import java.time.Instant;
import java.util.*;

public class TestModel {

    public String testId;
    public String description;     // @TestInfo.description

    // ---- The run of the test's <test> block (one report can hold UI and API blocks) ----
    public String tenant;
    public String app;
    public String env;
    public String mode;            // ui or api
    public String name;
    public String className;
    public String methodName;
    public Map<String,Object> dataSet = new HashMap<>();

    public String module;
    public String type;
    public String severity;
    public String category;

    // ---- Filtered Run Scope ----
    public boolean eligible = true;
    public String exclusionReason;
    public List<String> exclusionReasons = new ArrayList<>();
    public Map<String, String> filterSnapshot = new HashMap<>();

    public Instant startTime;
    public Instant endTime;
    public long durationMs;

    public String status; // PASSED, FAILED, SKIPPED, EXCLUDED
    public int retryCount = 0;

    public List<StepModel> steps = Collections.synchronizedList(new ArrayList<>());
    public List<AttachmentModel> attachments = Collections.synchronizedList(new ArrayList<>());

    public boolean isFlakyCandidate = false;
    public List<String> tags = new ArrayList<>();
    public String failureType;
    public String failureMessage;
    public String stackTrace;      // full (masked, capped) exception stack trace for line-wise debugging, like Extent's fail(throwable)
    public List<String> consoleErrors = new ArrayList<>(); // errors the page logged to its console, failed UI tests only (masked)

    // API calls kept for this test (bounded by framework.report.maxApiCallsPerTest; error and slow calls kept first)
    public List<ApiModel> apiCalls = Collections.synchronizedList(new ArrayList<>());

    // How many API calls were observed before capping, and whether the kept list above was truncated to the cap
    public int apiCallsObserved = 0;
    public boolean apiCallsTruncated = false;
}
