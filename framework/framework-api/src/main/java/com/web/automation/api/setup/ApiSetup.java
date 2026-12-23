package com.web.automation.api.setup;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.context.RunMode;
import com.web.automation.data.manager.TestDataManager;
import com.web.automation.database.connection.DbTargetResolver;
import com.web.automation.test_setup.ExecutionContextSetup;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

/**
 * Root of every API test class. Requires the {@code <test>} block to run in mode api, so an API class listed in a UI
 * block fails at once instead of half-working without a browser. No browser is started; each test builds its own
 * client and session (see {@code RestApiClient.forCurrentRun}).
 */
public class ApiSetup extends ExecutionContextSetup {

    @BeforeMethod(alwaysRun = true)
    public void requireApiMode() {
        RunContext run = RunContextHolder.currentOrNull();
        if (run == null) {
            throw new SkipException("No run context is bound. See the first setup failure of this <test> block.");
        }
        if (run.identity().mode() != RunMode.API) {
            throw new IllegalStateException(getClass().getSimpleName() + " is an API test but <test> '" + run.testName()
                    + "' runs in mode " + run.identity().mode().lower() + ". Put API classes in a <test> block with mode=api.");
        }
    }

    @AfterMethod(alwaysRun = true)
    public void releaseApiTestState() {
        TestDataManager.clearTestDataCache();
        DbTargetResolver.clearOverride();
    }
}
