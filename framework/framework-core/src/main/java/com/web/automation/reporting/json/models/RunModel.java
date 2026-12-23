package com.web.automation.reporting.json.models;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class RunModel {
    public String runId;
    public Instant startedAt;
    public Instant finishedAt; // null while running
    public String status; // RUNNING, COMPLETED, HALTED
    public Map<String,String> environment = new ConcurrentHashMap<>();
    public RunSummary summary = new RunSummary();
    public List<TestModel> tests = Collections.synchronizedList(new ArrayList<>());
    public String schemaVersion = "2.0"; // 2.0: testId is the text id of @TestInfo (e.g. ACME-SHOP-LOGIN-UI-001); environment carries tenant, app, mode
}
