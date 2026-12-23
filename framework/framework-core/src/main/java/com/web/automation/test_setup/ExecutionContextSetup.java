package com.web.automation.test_setup;

import com.web.automation.core.execution.ExecutionContext;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.BeforeTest;
import org.testng.annotations.Optional;
import org.testng.annotations.Parameters;
import com.web.automation.reporting.json.RunAggregator;

import static com.web.automation.core.execution.ExecutionContext.CONTEXT;

public class ExecutionContextSetup extends CoreSetup {

    // TestNG XML --> loadExecutionContext (runtime intent) --> @BeforeMethod / Listener --> Read @TestInfo (test facts) --> Compare intent vs facts --> Run or Skip
    @BeforeTest(alwaysRun = true)
    @Parameters({"category", "type", "severity", "roles", "tags"})
    public void loadExecutionContext(
            @Optional String category,
            @Optional String type,
            @Optional String severity,
            @Optional String roles,
            @Optional String tags) {

        // The filters belong to this <test> block: values left by an earlier block on this thread must not apply to it
        for (String filter : new String[]{"category", "type", "severity", "roles", "tags"}) {
            ExecutionContext.remove(filter);
        }

        ExecutionContext.put("category", category);
        ExecutionContext.put("type", type);
        ExecutionContext.put("severity", severity);
        ExecutionContext.put("roles", roles);
        ExecutionContext.put("tags", tags);

        LoggerUtils.info("Execution filters loaded: " + ExecutionContext.getAll());

        // Loads existing runId from RunAggregator into ExecutionContext
        String runId = RunAggregator.getInstance().getRunModel().runId;
        ExecutionContext.setRunId(runId);
        LoggerUtils.info("RUN_ID: " + runId);
    }

    // Returns runId from execution context
    public static String getRunId() {
        return CONTEXT.get().get("run_id");
    }

    // Stores runId in execution context
    public static void setRunId(String runId) {
        CONTEXT.get().put("run_id", runId);
    }
}