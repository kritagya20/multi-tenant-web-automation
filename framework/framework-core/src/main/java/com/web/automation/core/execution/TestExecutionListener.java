package com.web.automation.core.execution;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.reporting.json.RunAggregator;
import com.web.automation.reporting.json.models.TestModel;
import com.web.automation.database.connection.DBManager;
import com.web.automation.data.manager.TestDataManager;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.database.storage.TestStore;
import java.util.Arrays;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestResult;
import org.testng.SkipException;
import java.lang.reflect.Method;

public class TestExecutionListener implements IInvokedMethodListener {

    @Override
    public void beforeInvocation(IInvokedMethod method, ITestResult testResult) {
        if (!method.isTestMethod()) {
            return;
        }

        // No run context means CoreSetup already failed for this <test> block. Skip instead of opening a database
        // connection or reading config, so the setup error stays the single reported failure.
        if (RunContextHolder.currentOrNull() == null) {
            throw new SkipException("No run context is bound for this test; see the setup failure of its <test> block.");
        }

        Method testMethod = method.getTestMethod().getConstructorOrMethod().getMethod();
        TestMetaData meta = TestExecutionValidator.readFromAnnotation(testMethod);
        TestModel tm = RunAggregator.getInstance().getTest(TestIdContext.get());

        // Attach metadata early
        tm.module = meta.module;
        tm.type = meta.type;
        tm.severity = meta.severity;
        tm.category = meta.category;

        try {
            TestExecutionValidator.validate(meta);
        } catch (SkipException e) {

            // Mark as excluded instead of generic skipped
            tm.eligible = false;
            tm.status = "EXCLUDED";
            tm.exclusionReason = meta.exclusionReason;
            tm.exclusionReasons.addAll(meta.exclusionReasons);
            tm.filterSnapshot.putAll(meta.filterSnapshot);
            throw e;
        }

        // Database access is one switch (databases.enabled). Check the default database is reachable
        // before the test body runs, so an unreachable database fails here with the reason instead of mid-test.
        if (DBManager.isEnabled()) {
            DBManager.ensureAvailable();
        }

        // The values this test stored in an earlier run (same test id and data case) are removed, so a consumer can never read
        // the leftover of a run in which this test failed this time
        TestStore.beginOwner(storeOwner(testMethod, testResult));
        // Load the test data of this method from its class file
        TestDataManager.initializeTestRun(testMethod);
    }

    // test id plus the data case of the <test> block, e.g. "ACME-SHOP-LOGIN-UI-001#happy-path"
    private static String storeOwner(Method testMethod, ITestResult result) {
        TestInfo info = testMethod.getAnnotation(TestInfo.class);
        String id = info != null && !info.id().isBlank() ? info.id() : testMethod.getDeclaringClass().getSimpleName() + "." + testMethod.getName();
        String data = result.getTestContext().getCurrentXmlTest().getAllParameters().get("data");
        return id + "#" + (data != null ? data : Arrays.toString(result.getParameters()));
    }
    @Override
    public void afterInvocation(IInvokedMethod method, ITestResult testResult) {
        if (!method.isTestMethod()) {
            return;
        }

        TestStore.endOwner();

        // Clear per-test execution flags (pooled DB connections are returned after every query; nothing to close)
        ExecutionContext.remove("current_run_id");
        ExecutionContext.set("requires_db", false);
    }
}