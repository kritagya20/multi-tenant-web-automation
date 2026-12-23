package com.web.automation.reporting.extent;

import com.aventstack.extentreports.ExtentTest;
import org.testng.*;

public class ExtentMethodListener implements IInvokedMethodListener {

    @Override
    public void beforeInvocation(IInvokedMethod method, ITestResult result) {

        if (method.getTestMethod().isBeforeMethodConfiguration()) {
            String testName = resolveTestMethodName(method, result);

            if (testName != null && ExtentReportListener.getExtentInstance() != null) {

                // Always create a fresh node for each @BeforeMethod invocation
                // Each @BeforeMethod call corresponds to exactly one @Test method
                ExtentTest test = ExtentReportListener
                        .getExtentInstance()
                        .createTest(testName);

                ExtentReportListener.setCurrentTestNode(test);
            }
        }

        // @BeforeClass — one node per class, named after the class
        if (method.getTestMethod().isBeforeClassConfiguration()) {
            if (ExtentReportListener.getCurrentTestNode() == null
                    && ExtentReportListener.getExtentInstance() != null) {

                String className = result.getMethod().getRealClass().getSimpleName();
                ExtentTest test = ExtentReportListener
                        .getExtentInstance()
                        .createTest(className + " - Setup");

                ExtentReportListener.setCurrentTestNode(test);
            }
        }
    }

    @Override
    public void afterInvocation(IInvokedMethod method, ITestResult result) {
        // Nothing needed
    }

    // Resolves the exact @Test method name that this @BeforeMethod is being called for.
    // TestNG passes the actual test method instance through IInvokedMethod.
    private String resolveTestMethodName(IInvokedMethod method, ITestResult result) {
        try {
            // TestNG links the before method to its test method via the test method instance on the IInvokedMethod
            ITestNGMethod testMethod = method.getTestMethod();

            // For @BeforeMethod, TestNG internally tracks which test it belongs to.
            // We access it through the result's context for the current running test.
            Object[] parameters = result.getParameters();
            String contextTestName = result.getTestContext()
                    .getAttribute("currentTestMethod") != null
                    ? result.getTestContext().getAttribute("currentTestMethod").toString()
                    : null;

            if (contextTestName != null) return contextTestName;

            // Fallback: use the method name from the test result directly
            String name = result.getName();
            if (name != null && !name.equals(testMethod.getMethodName())) {
                return name;
            }

            // Second fallback: check currently running test from context
            ITestResult current = Reporter.getCurrentTestResult();
            if (current != null && current.getMethod().isTest()) {
                return current.getMethod().getMethodName();
            }

            return null;

        } catch (Exception e) {
            return null;
        }
    }
}