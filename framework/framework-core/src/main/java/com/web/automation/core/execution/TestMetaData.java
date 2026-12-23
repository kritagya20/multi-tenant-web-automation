package com.web.automation.core.execution;

import java.util.*;

public class TestMetaData {

    public String testName;
    public String module;
    public String type;
    public String severity;
    public String category;
    public Set<String> roles;
    public Set<String> tags;

    public boolean eligible = true; // Whether this test invocation is eligible to run
    public String exclusionReason; // First mismatch reason (authoritative)
    public List<String> exclusionReasons = new ArrayList<>(); // Optional: capture all mismatch reasons for deep analytics
    public Map<String, String> filterSnapshot = new HashMap<>(); // Snapshot of runtime filters used for this decision
}
