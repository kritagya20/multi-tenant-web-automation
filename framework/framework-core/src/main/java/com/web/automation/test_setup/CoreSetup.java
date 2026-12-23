package com.web.automation.test_setup;

import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.context.RunBanner;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextFactory;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.context.RunParameters;
import com.web.automation.database.connection.DBManager;
import com.web.automation.database.storage.TestStore;
import org.testng.ITestContext;
import org.testng.SkipException;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.AfterTest;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeSuite;
import org.testng.annotations.BeforeTest;

/**
 * Root of every test class. For each TestNG {@code <test>} block it reads and validates the run parameters
 * (tenant, app, env, mode, ...), loads the configuration, and binds the resulting {@link RunContext};
 * any problem fails here, before a browser or database connection is opened.
 * The context is re-attached to whichever thread runs a class or method, so parallel blocks stay isolated.
 */
public class CoreSetup {

    // Forgets run contexts left over from an earlier suite in the same JVM
    @BeforeSuite(alwaysRun = true)
    public void coreResetRunContexts() {
        RunContextHolder.reset();
    }


    // Resolves parameters and configuration of this <test> block and binds them to the calling thread.
    @BeforeTest(alwaysRun = true)
    public void coreBindRunContext(ITestContext testContext) {
        String testName = testContext.getCurrentXmlTest().getName();
        RunParameters parameters = RunParameters.resolve(System::getProperty, testContext.getCurrentXmlTest().getAllParameters());
        RunContext context = RunContextFactory.create(testName, parameters, ConfigEnvironment.system());
        RunContextHolder.bind(testName, context);
        RunBanner.log(context);
    }

    // The thread that runs a class may differ from the thread that ran @BeforeTest
    @BeforeClass(alwaysRun = true)
    public void coreAttachRunContextForClass(ITestContext testContext) {
        attachOrSkip(testContext);
    }

    // Same for every test method, so parallel methods and pooled threads always see their own block's context
    @BeforeMethod(alwaysRun = true)
    public void coreAttachRunContextForMethod(ITestContext testContext) {
        attachOrSkip(testContext);
    }

    // The context stays registered so reports built after the tests can still read the configuration
    @AfterTest(alwaysRun = true)
    public void coreDetachRunContext() {
        RunContextHolder.detach();
    }

    // Releases suite-wide resources: the test-data store and every database connection pool
    @AfterSuite(alwaysRun = true)
    public void clearTestStore() {
        TestStore.clear();
        DBManager.shutdown();
    }

    // When @BeforeTest failed there is no context. Skip quietly so the one real failure (the setup error) stays the
    // only failure in the report instead of every test failing with a secondary message.
    private static void attachOrSkip(ITestContext testContext) {
        String testName = testContext.getCurrentXmlTest().getName();
        if (!RunContextHolder.isRegistered(testName)) {
            throw new SkipException("No run context for <test> '" + testName + "': its run parameters or configuration failed "
                    + "validation in @BeforeTest. Fix that first failure.");
        }
        RunContextHolder.attach(testName);
    }
}
