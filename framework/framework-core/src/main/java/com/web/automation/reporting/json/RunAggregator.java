package com.web.automation.reporting.json;

import com.web.automation.reporting.json.models.RunModel;
import com.web.automation.reporting.json.models.TestModel;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.time.Duration;

/**
 * Aggregates test-level events into a RunModel snapshot.
 *
 * Changes:
 *  - Populate run.environment with the effective env (from system property `env`).
 *  - Make getRunModel() compute the summary counts from the current testMap state,
 *    instead of relying solely on atomic counters which can getConfigData out-of-sync in complex flows.
 *    This makes the output consistent and robust under parallel execution and partial failures.
 */
public class RunAggregator {
    private static RunAggregator INSTANCE = new RunAggregator();
    private final RunModel run;
    private final ConcurrentMap<String, TestModel> testMap = new ConcurrentHashMap<>();

    // Keep atomic counters for fast updates but recompute on snapshot to be authoritative
    private final AtomicInteger total = new AtomicInteger(0);
    private final AtomicInteger passed = new AtomicInteger(0);
    private final AtomicInteger failed = new AtomicInteger(0);
    private final AtomicInteger skipped = new AtomicInteger(0);

    private RunAggregator() {
        run = new RunModel();
        run.runId = DateTimeFormatter.ofPattern("yyyyMMdd__HHmmss")
                .withZone(ZoneId.systemDefault()).format(Instant.now()) + "__" + UUID.randomUUID().toString().substring(0,6);
        run.startedAt = Instant.now();
        run.status = "RUNNING";

        // Ensure environment info is set early and stays accurate.
        // Read from system property (set via TestNG param or -Denv=...); default to 'qa'.
        String env = System.getProperty("env", "uat");
        if (run.environment == null) run.environment = new LinkedHashMap<>();
        run.environment.put("env", env);
    }

    public static RunAggregator getInstance() { return INSTANCE; }

    /**
     * Return the authoritative RunModel snapshot. Recomputes summary counts by iterating
     * over testMap to avoid mismatches caused by race conditions or missed counter updates.
     */
    public RunModel getRunModel() {
        // recompute counts from testMap to be authoritative
        int tTotal = 0, tPassed = 0, tFailed = 0, tSkipped = 0, tExcluded = 0, tFlaky = 0;

        for (TestModel tm : testMap.values()) {
            tTotal++;

            if (!tm.eligible) {
                tExcluded++;
                continue;
            }

            if (tm.isFlakyCandidate) {
                tFlaky++;
            }

            String s = tm.status;
            if ("PASSED".equalsIgnoreCase(s)) tPassed++;
            else if ("FAILED".equalsIgnoreCase(s)) tFailed++;
            else if ("SKIPPED".equalsIgnoreCase(s)) tSkipped++;
            // other statuses (UNKNOWN) are not counted as passed/failed/skipped
        }

        run.summary.total = tTotal;
        run.summary.passed = tPassed;
        run.summary.failed = tFailed;
        run.summary.skipped = tSkipped;
        run.summary.flaky = tFlaky;
        run.summary.excluded = tExcluded;

        if (run.startedAt != null && run.finishedAt != null) {
            run.summary.durationMs = Duration.between(run.startedAt, run.finishedAt).toMillis();
        }

        return run;
    }

    /**
     * Register test start: keep it in the map and in run.tests list (which is serialized).
     * Use testId as a unique key. If a duplicate testId is registered, we keep the first
     * occurrence to avoid overwriting previous test entries.
     */
    public void registerTestStart(TestModel test) {
        // putIfAbsent to avoid accidental overwrite of earlier registration
        if (test == null || test.testId == null) {
            return;
        }
        TestModel prev = testMap.putIfAbsent(test.testId, test);
        if (prev == null) {
            run.tests.add(test);
        }
    }

    /**
     * Listener-driven methods to set test outcome. They set the TestModel status if present.
     * We do not rely exclusively on atomic counters — snapshot recompute will be authoritative.
     */
    public void registerTestSuccess(String testId) {
        TestModel t = find(testId);
        if (t != null) {
            t.status = "PASSED";
            t.failureType = null;
        }
    }

    public void registerTestFailure(String testId) {
        TestModel t = find(testId);
        if (t != null) {
            t.status = "FAILED";
        }
    }

    public void registerTestSkipped(String testId) {
        TestModel t = find(testId);
        if (t != null) {

            // Do not override EXCLUDED status
            // Excluded tests are filtered out before execution and must not be treated as skipped
            if (!t.eligible) {
                t.status = "EXCLUDED";
                return;
            }

            // Eligible test that was skipped during execution
            t.status = "SKIPPED";
        }
    }


    // The test registered under the id, or null. A null id (a test TestNG failed or skipped before onTestStart ran,
    // for example after a setup failure) is not an error: there is simply nothing to update.
    public TestModel getTest(String testId) { return find(testId); }

    private TestModel find(String testId) {
        return testId == null ? null : testMap.get(testId);
    }

    public void markFinished() {
        run.finishedAt = Instant.now();
        run.status = "COMPLETED";
    }

    public void markHalted() {
        run.finishedAt = Instant.now();
        run.status = "HALTED";
    }
}
