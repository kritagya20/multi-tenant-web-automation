package com.web.automation.reporting.extent;

import com.aventstack.extentreports.*;
import com.aventstack.extentreports.markuputils.*;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import com.web.automation.core.config.SecretText;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.execution.ExecutionContext;
import com.web.automation.core.execution.TestIdContext;
import com.web.automation.data.provider.TestData;
import com.web.automation.reporting.analytics.InsightsGenerator;
import com.web.automation.utils.logger.HtmlEscaper;
import com.web.automation.reporting.analytics.RunCoverage;
import com.web.automation.reporting.analytics.ApiCallBudget;
import com.web.automation.reporting.analytics.ApiStepCorrelator;
import com.web.automation.reporting.json.JsonWriter;
import com.web.automation.reporting.json.RunAggregator;
import com.web.automation.reporting.json.ThreadEventCollector;
import com.web.automation.reporting.evidence.TestEvidenceRegistry;
import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.reporting.json.models.AttachmentModel;
import com.web.automation.reporting.json.models.TestModel;
import com.web.automation.reporting.json.FailureClassifier;
import com.web.automation.utils.ExcelUtils;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.*;
import com.web.automation.core.annotation.TestInfo;

import java.lang.reflect.Method;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.*;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ExtentReportListener implements ITestListener, ISuiteListener, IConfigurationListener {

    private static ExtentReports REPORT;
    private static String BASE_DIR;
    private static final ThreadLocal<ExtentTest> NODE = new ThreadLocal<>();
    private static volatile boolean reportFlushed = false;
    private static volatile ExtentTest LAST_ACTIVE_NODE = null;
    private volatile EnvironmentMetadataResolver badges = new EnvironmentMetadataResolver();
    private JsonWriter writer;

    @Override
    public void onStart(ISuite suite) {
        SETUP_FAILURES.clear();
        badges = new EnvironmentMetadataResolver();
        initExtent(ReportFolders.forSuite(suite));
        initJson();
        // Best-effort placeholder: @BeforeTest/@BeforeMethod (CoreSetup, BrowserSetup,
        // ExecutionContextSetup) haven't run yet at suite onStart, so this will resolve to
        // NA/REGRESSION defaults. Refreshed with live values in onTestStart below.
        refreshEnvironmentMetadata();
    }

    // Reads the actual TestNG-driven config from the framework's own getters — never from
    // JVM system properties, which TestNG XML <parameter> values are not exposed as.
    private void refreshEnvironmentMetadata() {
        // Badges collect the runs of every <test> block seen so far (before any run is bound they stay NA)
        Map<String, String> resolved = badges.record(RunContextHolder.currentOrNull(), ExecutionContext.get("tags"));
        RunAggregator.getInstance().getRunModel().environment.putAll(resolved);
    }

    private void initExtent(String tenantAppFolder) {
        try {
            ZoneId zone = ZoneId.of("Asia/Kolkata");
            String ts = ZonedDateTime.now(zone)
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd__HH-mm-ss"));

            String rootDirOverride = System.getProperty("report.root.dir");
            if (rootDirOverride != null && !rootDirOverride.isBlank()) {
                BASE_DIR = Paths.get(rootDirOverride, "ExtentReports", tenantAppFolder, ts).toString();
            } else {
                BASE_DIR = Paths.get(System.getProperty("user.dir"), "ExtentReports", tenantAppFolder, ts).toString();
            }
            Files.createDirectories(Paths.get(BASE_DIR));

            String reportFilename = System.getProperty("report.filename", "AutomationReport.html");
            String reportTitle   = System.getProperty("report.title",    "Automation Report");
            String reportName    = System.getProperty("report.name",     "Execution Results");

            REPORT = new ExtentReports();
            // The Extent HTML (AutomationReport.html) now duplicates the single-pane insights.html, so it is opt-in to
            // keep the report folder small. REPORT itself is always created so live node logging never NPEs; without a
            // reporter attached, flush() is a harmless no-op. Enable the HTML with -Dreport.extent=true.
            boolean extentHtml = Boolean.parseBoolean(System.getProperty("report.extent", "false"));
            if (extentHtml) {
                String htmlPath = Paths.get(BASE_DIR, reportFilename).toString();
                ExtentSparkReporter spark = new ExtentSparkReporter(htmlPath);
                REPORT.attachReporter(spark);
                spark.config().setDocumentTitle(reportTitle);
                spark.config().setReportName(reportName);
                spark.config().setTheme(Theme.STANDARD);
            } else {
                LoggerUtils.info("[REPORT] Extent HTML disabled by default — open insights.html for the full report. Enable with -Dreport.extent=true");
            }

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    if (reportFlushed) return;  // normal completion already handled

                    ExtentTest activeNode = LAST_ACTIVE_NODE;
                    if (activeNode != null) {
                        LoggerUtils.warn("Execution aborted / killed — generating failsafe reports for completed tests up to this point");
                    }

                    // 1. Mark run as HALTED
                    RunAggregator.getInstance().markHalted();

                    // 2. Persist snapshot JSON to disk immediately
                    if (writer != null) {
                        try { writer.writeSnapshot(true); writer.stop(); }
                        catch (Exception ignored) {}
                    }

                    // 3. Generate Insights HTML report (with Halted Banner)
                    try {
                        InsightsGenerator.generateInsights(Paths.get(BASE_DIR));
                    } catch (Exception e) {
                        System.err.println("Failsafe Insights generation failed: " + e.getMessage());
                    }

                    // 4. Export TestSummary.xlsx Excel report
                    try {
                        exportCorrelatedExcelReport();
                    } catch (Exception e) {
                        System.err.println("Failsafe Excel export failed: " + e.getMessage());
                    }

                    // 4b. Extra artifacts of the test layers (never throws)
                    TestEvidenceRegistry.onSuiteFinish(Paths.get(BASE_DIR));

                    // 5. Flush Extent HTML report
                    if (REPORT != null) {
                        applySystemInfo();
                        REPORT.flush();
                        LoggerUtils.info("[FAILSAFE] All reports (Extent, Insights, Excel) successfully flushed to: " + BASE_DIR);
                    }

                    reportFlushed = true;

                    // let test layers release browsers and other external resources
                    TestEvidenceRegistry.onAbort();

                } catch (Exception e) {
                    LoggerUtils.error("[FAILSAFE] Shutdown hook failed: " + e.getMessage(), e);
                }
            }, "extent-failsafe-shutdown-hook"));

        } catch (Exception e) {
            LoggerUtils.error("Extent Init Failed: " + e.getMessage(), e);
        }
    }

    private void initJson() {
        Path out = Paths.get(BASE_DIR, "runJson");
        writer = new JsonWriter(out);
        writer.startPeriodicFlush(10);
    }

    @Override
    public void onTestStart(ITestResult result) {
        // By now @BeforeTest/@BeforeMethod (CoreSetup, BrowserSetup, ExecutionContextSetup)
        // have run for this test, so the framework's config getters carry real values.
        refreshEnvironmentMetadata();

        String testName = result.getMethod().getMethodName();

        ExtentTest test = NODE.get();
        if (test == null) {
            test = REPORT.createTest(testName);
            NODE.set(test);
        } else {
            test.getModel().setName(testName);
            NODE.set(test);
        }

        setCurrentTestNode(test);

        TestModel model = new TestModel();
        String className = result.getMethod().getRealClass().getSimpleName();
        String defaultId = className
                + "." + result.getMethod().getMethodName()
                + "#" + Thread.currentThread().getId()
                + "#" + (int)(System.currentTimeMillis() * 0.001);

        model.testId = defaultId;
        model.name = testName;
        model.className = result.getTestClass().getName();
        model.methodName = result.getMethod().getMethodName();
        recordRun(model, test);

        try {
            Method method = result.getMethod().getConstructorOrMethod().getMethod();
            if (method.isAnnotationPresent(TestInfo.class)) {
                TestInfo info = method.getAnnotation(TestInfo.class);
                if (!info.id().isBlank()) {
                    model.testId = info.id();
                }
                model.description = info.description().isBlank() ? null : info.description();
                model.module = info.module();
                model.type = info.type();
                model.severity = info.severity();
                model.category = info.category();
                if (info.tags().length > 0) {
                    model.tags.addAll(Arrays.asList(info.tags()));
                }
            } else if (result.getMethod().getRealClass().isAnnotationPresent(TestInfo.class)) {
                TestInfo info = (TestInfo) result.getMethod().getRealClass().getAnnotation(TestInfo.class);
                if (!info.id().isBlank()) {
                    model.testId = info.id();
                }
            }
        } catch (Exception e) {
            LoggerUtils.error("Reflection failure: " + e.getMessage(), e);
        }

        Object[] params = result.getParameters();
        String datasetSuffix = "";

        if (params != null && params.length > 0) {
            for (int i = 0; i < params.length; i++) {
                Object p = params[i];
                if (p instanceof TestData td) {
                    String paramInfo = td.getSummaryString();
                    model.dataSet.put("param_" + i, paramInfo);

                    String caseName = td.getString("case_name");
                    if (caseName == null) caseName = td.getString("case");

                    if (caseName != null && !caseName.trim().isEmpty()) {
                        datasetSuffix = " [" + caseName + "]";
                    } else if (td.raw().has("_row")) {
                        datasetSuffix = " [Row " + td.raw().optInt("_row") + "]";
                    } else {
                        datasetSuffix = " [Dataset " + (i + 1) + "]";
                    }
                } else if (p != null) {
                    model.dataSet.put("param_" + i, String.valueOf(p));
                    datasetSuffix = " [" + p + "]";
                }
            }
        }

        if (!datasetSuffix.isEmpty()) {
            model.testId = model.testId + datasetSuffix;
            model.name = model.name + datasetSuffix;
        }
        // The same class and dataset in a second <test> block (a journey reusing a step) is a separate run of it: name the
        // block so it gets its own entry instead of being merged into the first one (FC-004)
        String block = result.getTestContext() == null ? null : result.getTestContext().getName();
        if (block != null && RunAggregator.getInstance().getTest(model.testId) != null) {
            model.testId = model.testId + " {" + block + "}";
            model.name = model.name + " {" + block + "}";
        }

        TestIdContext.set(model.testId);

        RunAggregator.getInstance().registerTestStart(model);
        ThreadEventCollector.init(model);
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        TestModel model = ThreadEventCollector.get();

        // Correlate captured API calls BEFORE declaring success, so a backend HTTP 500 that the
        // test assertions did not catch is still surfaced as a hard backend failure (fail loudly).
        if (model != null) {
            int failedAttempts = result.getTestContext()
                    .getFailedTests().getResults(result.getMethod()).size();
            if (failedAttempts > 0) {
                model.retryCount = failedAttempts;
                model.isFlakyCandidate = true;
                NODE.get().info("⚠ FLAKY — passed after " + failedAttempts + " retry attempt(s)");
            }
            correlateApiLogsToTest(model);
        }

        // Only browser-captured calls: an API test validates its own responses and may expect a 500
        List<ApiModel> browserCalls = model == null ? List.of() : FailureClassifier.capturedByBrowser(model.apiCalls);
        boolean backendFailure = FailureClassifier.hasServerError500(browserCalls);

        if (backendFailure) {
            // STRICT: an HTTP 500 means the backend broke. Even though TestNG saw no assertion
            // failure, we override the outcome to FAILED and surface the backend error object.
            model.status = "FAILED";
            model.failureType = FailureClassifier.BACKEND_SERVER_ERROR_500;
            model.failureMessage = FailureClassifier.describeServerError(
                    FailureClassifier.findServerError500(browserCalls));
            NODE.get().fail(MarkupHelper.createLabel(
                    result.getName() + " FAILED — BACKEND HTTP 500 DETECTED", ExtentColor.RED));
            NODE.get().info("Failure Category: " + FailureClassifier.BACKEND_SERVER_ERROR_500);
            logBackendServerErrorLoudly(model);
            RunAggregator.getInstance().registerTestFailure(TestIdContext.get());
        } else {
            NODE.get().pass(MarkupHelper.createLabel(result.getName() + " PASSED", ExtentColor.GREEN));
            RunAggregator.getInstance().registerTestSuccess(TestIdContext.get());
        }

        // Let test layers release per-thread caches (e.g. captured network logs) to prevent memory leaks
        TestEvidenceRegistry.afterTest();

        ThreadEventCollector.finalizeTest();

        // Immediately write atomic JSON snapshot to disk for real-time persistence and abrupt termination failsafe
        try { if (writer != null) writer.writeSnapshot(false); } catch (Exception ignored){}

        NODE.remove();
        TestIdContext.clear();

        // Fail loudly at the TestNG level so the suite result also reflects the backend failure.
        if (backendFailure) {
            throw new AssertionError("STRICT BACKEND FAILURE: HTTP 500 captured during '"
                    + result.getName() + "'. " + model.failureMessage);
        }
    }

    @Override
    public void onTestFailure(ITestResult result) {
        ensureNode(result);
        NODE.get().fail(result.getThrowable());

        Throwable ex = result.getThrowable();

        TestModel model = ThreadEventCollector.get();
        if (model != null) {
            // Correlate captured API calls FIRST so the strict HTTP-500 backend check can run
            // against them before we decide the failure category.
            correlateApiLogsToTest(model);

            // STRICT backend analysis: if any captured API call returned HTTP 500, the failure is
            // attributed authoritatively to the backend and the captured error object is surfaced.
            String[] classified = FailureClassifier.classifyWithApiContext(ex, model.apiCalls);
            model.failureType = classified[0];
            model.failureMessage = classified[1];
            model.stackTrace = stackTraceOf(ex);
            NODE.get().info("Failure Category: " + classified[0]);

            if (FailureClassifier.BACKEND_SERVER_ERROR_500.equals(classified[0])) {
                logBackendServerErrorLoudly(model);
            }

            List<String> consoleErrors = TestEvidenceRegistry.collectConsoleErrors();
            if (!consoleErrors.isEmpty()) {
                model.consoleErrors = consoleErrors.stream().map(line -> SecretText.truncate(SecretText.mask(line), 1000)).toList();
                NODE.get().info("Browser console errors (" + model.consoleErrors.size() + "):<pre>"
                        + HtmlEscaper.escape(String.join("\n", model.consoleErrors)) + "</pre>");
            }

            TestEvidenceRegistry.captureScreenshot(result.getName()).ifPresent(screenshotPath -> {
                AttachmentModel att = new AttachmentModel();
                att.type = "screenshot";
                att.path = "Screenshots/" + Paths.get(screenshotPath).getFileName().toString();
                model.attachments.add(att);
            });
        }

        RunAggregator.getInstance().registerTestFailure(TestIdContext.get());

        // Let test layers release per-thread caches (e.g. captured network logs) to prevent memory leaks
        TestEvidenceRegistry.afterTest();

        ThreadEventCollector.finalizeTest();

        // Immediately write atomic JSON snapshot to disk for real-time persistence and abrupt termination failsafe
        try { if (writer != null) writer.writeSnapshot(false); } catch (Exception ignored){}

        NODE.remove();
        TestIdContext.clear();
    }

    // First setup/teardown failure of each <test> block: the root cause the skipped tests of that block point to
    private static final Map<String, String> SETUP_FAILURES = new ConcurrentHashMap<>();

    // Stack trace of each block's first setup failure, so its skipped tests can show the full trace, not just the message
    private static final Map<String, String> SETUP_FAILURE_TRACES = new ConcurrentHashMap<>();

    // A failed @Before*/@After* method is not a test, so TestNG reports it only through this callback. Without it the
    // report shows a block of SKIPPED tests and the error itself only in the console.
    @Override
    public void onConfigurationFailure(ITestResult result) {
        String method = result.getMethod().getRealClass().getSimpleName() + "." + result.getMethod().getMethodName();
        String block = result.getTestContext() == null ? "suite" : result.getTestContext().getCurrentXmlTest().getName();
        Throwable cause = result.getThrowable();
        String message = SecretText.truncate(SecretText.mask(cause == null ? "no exception" : cause.getClass().getSimpleName() + ": " + cause.getMessage()), 2000);
        SETUP_FAILURES.putIfAbsent(block, method + " - " + message);
        if (cause != null) {
            SETUP_FAILURE_TRACES.putIfAbsent(block, stackTraceOf(cause));
        }
        LoggerUtils.warn("Setup failed in <test> '" + block + "': " + method + " - " + message);
        if (REPORT != null) {
            REPORT.createTest("SETUP FAILED - " + block + ": " + method)
                    .assignCategory("Setup failure")
                    .fail(MarkupHelper.createCodeBlock(message));
        }
    }
    @Override
    public void onTestSkipped(ITestResult result) {
        ensureNode(result);
        TestModel model = RunAggregator.getInstance().getTest(TestIdContext.get());

        if (model != null && !model.eligible) {
            model.status = "EXCLUDED";
            NODE.get().skip("EXCLUDED (filtered out)");
        } else {
            // Say WHY it was skipped: a failed @Before* setup or a failed dependency, otherwise the report shows
            // only "SKIPPED" and the cause is left in the console
            String[] reason = skipReason(result);
            NODE.get().skip(reason == null ? "SKIPPED" : "SKIPPED - " + reason[0] + ": " + reason[1]);
            if (model != null && reason != null) {
                model.failureType = reason[0];
                model.failureMessage = reason[1];
                // Attach the setup failure's full trace so a setup-skipped test shows why, not just "SKIPPED"
                if ("SKIPPED_SETUP_FAILURE".equals(reason[0]) && model.stackTrace == null) {
                    String block = result.getTestContext() == null ? null : result.getTestContext().getCurrentXmlTest().getName();
                    if (block != null) {
                        model.stackTrace = SETUP_FAILURE_TRACES.get(block);
                    }
                }
            }
            RunAggregator.getInstance().registerTestSkipped(TestIdContext.get());
        }

        // Let test layers release per-thread caches (e.g. captured network logs) to prevent memory leaks
        TestEvidenceRegistry.afterTest();

        ThreadEventCollector.finalizeTest();

        // Immediately write atomic JSON snapshot to disk for real-time persistence and abrupt termination failsafe
        try { if (writer != null) writer.writeSnapshot(false); } catch (Exception ignored){}

        NODE.remove();
        TestIdContext.clear();
    }

    @Override
    public void onFinish(ISuite suite) {
        RunAggregator.getInstance().markFinished();

        try {
            writer.writeSnapshot(true);
            writer.stop();
        } catch (Exception ignored) {}

        // Every artifact is written on its own: one failing (Excel, insights, workbook) must not stop the others or the
        // Extent flush, and the run must still count as finished so the shutdown hook does not mark it HALTED (FC-002)
        try {
            finishStep("Insights", () -> {
                InsightsGenerator.generateInsights(Paths.get(BASE_DIR));
                ExtentTest insights = REPORT.createTest("Insights & Metrics");
            insights.info("Open Dashboard → <a href='insights.html' target='_blank'>Insights Report</a>");
            });
            finishStep("Coverage", () -> {
                RunCoverage coverage = RunCoverage.of(RunAggregator.getInstance().getRunModel());
                LoggerUtils.info("[COVERAGE] " + coverage.line());
                ExtentTest node = REPORT.createTest("Coverage of this run");
                node.info(HtmlEscaper.escape(coverage.line()) + coverage.detailsHtml());
            });            finishStep("Excel summary", this::exportCorrelatedExcelReport);
            finishStep("Test layer artifacts", () -> TestEvidenceRegistry.onSuiteFinish(Paths.get(BASE_DIR)));
            finishStep("System info", ExtentReportListener::applySystemInfo);
        } finally {
            REPORT.flush();
            reportFlushed = true;
        }
    }

    // {category, message} of a skip, or null when TestNG gives no cause (e.g. a plain SkipException without text).
    // Masked and capped like every other report text.
    static String[] skipReason(ITestResult result) {
        List<ITestNGMethod> causedBy = result.getSkipCausedBy();
        Throwable cause = result.getThrowable();
        if (causedBy != null && !causedBy.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (ITestNGMethod m : causedBy) {
                names.add(m.getRealClass().getSimpleName() + "." + m.getMethodName());
            }
            String category = causedBy.stream().allMatch(ITestNGMethod::isTest) ? "SKIPPED_DEPENDENCY" : "SKIPPED_SETUP_FAILURE";
            String block = result.getTestContext() == null ? null : result.getTestContext().getCurrentXmlTest().getName();
            String root = block == null ? null : SETUP_FAILURES.get(block);
            String detail = root != null ? " - root cause: " + root
                    : cause == null || cause.getMessage() == null ? "" : " (" + cause.getMessage() + ")";
            return new String[]{category, SecretText.truncate(SecretText.mask("caused by " + String.join(", ", names) + detail), 2000)};
        }
        if (cause != null && cause.getMessage() != null) {
            return new String[]{"SKIPPED", SecretText.truncate(SecretText.mask(cause.getClass().getSimpleName() + ": " + cause.getMessage()), 2000)};
        }
        return null;
    }
    // Runs one end-of-suite step; a failure is logged as a warning and the next step still runs
    private static void finishStep(String name, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | AssertionError e) {
            LoggerUtils.warn(name + " could not be written: " + e);
        }
    }

    // Loudly logs the backend HTTP 500 error object into the Extent report. This is a STRICT
    // backend-failure signal: the captured error payload (the "error object" visible on the
    // dashboard) is rendered in a red code block together with the endpoint and correlation id,
    // so the report leaves no doubt the root cause is the backend, not the test.
    private void logBackendServerErrorLoudly(TestModel model) {
        try {
            if (model == null || NODE.get() == null) return;
            List<ApiModel> five00s = new ArrayList<>();
            for (ApiModel api : model.apiCalls) {
                if (api != null && api.statusCode == 500) five00s.add(api);
            }
            if (five00s.isEmpty()) return;

            NODE.get().fail(MarkupHelper.createLabel(
                    "STRICT BACKEND FAILURE — HTTP 500 returned by " + five00s.size()
                            + " API call(s). Root cause is the BACKEND.", ExtentColor.RED));

            for (ApiModel api : five00s) {
                String corr = (api.correlationId != null && !api.correlationId.isBlank()) ? api.correlationId : "-";
                String errorObject = (api.responseMessage != null && !api.responseMessage.isBlank())
                        ? api.responseMessage.trim()
                        : "(empty response body)";

                StringBuilder detail = new StringBuilder();
                detail.append("HTTP 500 INTERNAL SERVER ERROR\n")
                        .append("Endpoint      : ").append(api.url).append('\n')
                        .append("Type          : ").append(api.type).append('\n')
                        .append("Duration (ms) : ").append(api.durationMs).append('\n')
                        .append("Correlation ID: ").append(corr).append('\n')
                        .append("Error Object  : ").append(errorObject);

                // Render the backend error object as a code block in the Extent HTML report.
                NODE.get().fail(MarkupHelper.createCodeBlock(detail.toString()));
                LoggerUtils.error("STRICT BACKEND FAILURE | HTTP 500 | endpoint=" + api.url
                        + " | correlationId=" + corr + " | error=" + errorObject);
            }
        } catch (Exception e) {
            LoggerUtils.warn("Failed to log backend HTTP 500 error object: " + e.getMessage());
        }
    }

    // Full exception stack trace as text (masked, capped) so the report shows line-wise errors like Extent's fail(throwable).
    private static String stackTraceOf(Throwable t) {
        if (t == null) return null;
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return SecretText.truncate(SecretText.mask(sw.toString()), 8000);
    }

    // Adds the API calls the test layers observed during this test (e.g. the browser's network traffic) to the model,
    // bounded by framework.report.maxApiCallsPerTest so one chatty test cannot inflate the run JSON. Error and slow
    // calls are kept first; apiCallsObserved/apiCallsTruncated record what was seen and whether anything was dropped.
    private void correlateApiLogsToTest(TestModel model) {
        List<ApiModel> apiModels = TestEvidenceRegistry.collectApiCalls();
        if (apiModels.isEmpty()) {
            return;
        }
        List<ApiModel> combined = new ArrayList<>(model.apiCalls);
        combined.addAll(apiModels);
        ApiCallBudget.Result budgeted = ApiCallBudget.apply(combined, apiCallCap());
        model.apiCalls.clear();
        model.apiCalls.addAll(budgeted.kept);
        model.apiCallsObserved = budgeted.observed;
        model.apiCallsTruncated = budgeted.truncated;
        // Place each kept call within the step it happened in, so the report can show one scenario timeline.
        ApiStepCorrelator.assign(model.steps, model.apiCalls);
    }

    // The per-test API-call cap of the calling thread's run; the static fallback when no run is bound. Never throws:
    // a misconfigured value falls back to the default so reporting cannot break a test.
    private static int apiCallCap() {
        try {
            RunContext run = RunContextHolder.currentOrNull();
            if (run != null) {
                return run.config().requireInt("framework.report.maxApiCallsPerTest");
            }
        } catch (RuntimeException ignored) {
            // fall through to the default
        }
        return ApiCallBudget.WITHOUT_RUN_CAP;
    }

    // Generates TestSummary.xlsx with 2 Correlated Tabs:
    // Tab 1: Executive Summary
    // Tab 2: Step & API Execution Trace (Pinpoint diagnostic sheet)
    private void exportCorrelatedExcelReport() {
        try {
            // Tab 1: Summary Rows
            String[] summaryHeaders = {"Test ID", "Test Name", "Description", "Class", "Module", "Mode", "Status", "Duration (s)", "Failure Category", "Failure Message", "Flaky", "Retries", "API Errors", "API Calls (kept/observed)", "Tags", "Data Set"};
            List<String[]> summaryRows = new ArrayList<>();

            // Tab 2: Step & API Trace Rows
            String[] traceHeaders = {"Test ID", "Test Name", "Data Set / Parameters", "Step #", "Step Action", "Step Status", "Triggered API Endpoint", "HTTP Status", "Response Time (ms)", "API Error / Status Message", "API Type", "Diagnostic Alert", "Correlation ID"};
            List<String[]> traceRows = new ArrayList<>();

            for (TestModel t : RunAggregator.getInstance().getRunModel().tests) {
                String dataSetStr = "NA";
                if (t.dataSet != null && !t.dataSet.isEmpty()) {
                    if (t.dataSet.containsKey("param_0")) {
                        dataSetStr = String.valueOf(t.dataSet.get("param_0"));
                    } else {
                        dataSetStr = t.dataSet.toString();
                    }
                }
                long apiErrCount = t.apiCalls.stream().filter(a -> a.isError).count();
                String testId = t.testId != null && !t.testId.isBlank() ? t.testId : (t.name != null ? t.name : "N/A");

                int keptCalls = t.apiCalls.size();
                int observedCalls = t.apiCallsObserved > keptCalls ? t.apiCallsObserved : keptCalls;
                String apiCallsCell = t.apiCallsTruncated
                        ? keptCalls + "/" + observedCalls + " (capped)"
                        : String.valueOf(keptCalls);

                String tagsCell = (t.tags == null || t.tags.isEmpty()) ? "" : String.join(", ", t.tags);

                summaryRows.add(new String[]{
                        testId,
                        t.name != null ? t.name : "",
                        t.description != null ? t.description : "",
                        t.className != null ? t.className : "",
                        t.module != null ? t.module : "",
                        t.mode != null ? t.mode.toUpperCase(Locale.ROOT) : "",
                        t.status != null ? t.status : "",
                        String.format("%.2f", t.durationMs / 1000.0),
                        t.failureType != null ? t.failureType : "",
                        t.failureMessage != null ? t.failureMessage : "",
                        t.isFlakyCandidate ? "Yes" : "No",
                        String.valueOf(t.retryCount),
                        String.valueOf(apiErrCount),
                        apiCallsCell,
                        tagsCell,
                        dataSetStr
                });

                // Populate Step & API Trace tab
                traceRows.addAll(ExcelTraceRowBuilder.buildTraceRows(t, testId, dataSetStr));
            }

            List<ExcelUtils.SheetData> sheets = List.of(
                    new ExcelUtils.SheetData("Test Execution Summary", summaryHeaders, summaryRows),
                    new ExcelUtils.SheetData("Step & API Execution Trace", traceHeaders, traceRows)
            );

            ExcelUtils.exportMultiSheetToExcel(BASE_DIR, "TestSummary.xlsx", sheets);
        } catch (Exception e) {
            LoggerUtils.error("Excel export failed: " + e.getMessage(), e);
        }
    }

    // The run of the test's <test> block, on the JSON model and as Extent categories (mode, tenant-app) for filtering
    private static void recordRun(TestModel model, ExtentTest test) {
        RunContext run = RunContextHolder.currentOrNull();
        if (run == null) {
            return;
        }
        model.tenant = run.identity().tenant().value();
        model.app = run.identity().app().value();
        model.env = run.identity().env().value();
        model.mode = run.identity().mode().lower();
        test.assignCategory("MODE: " + model.mode.toUpperCase(Locale.ROOT));
        test.assignCategory(model.tenant.toUpperCase(Locale.ROOT) + "-" + model.app.toUpperCase(Locale.ROOT));
    }

    // Suite badges as Extent system info (dashboard), set just before a flush
    private static void applySystemInfo() {
        RunAggregator.getInstance().getRunModel().environment.forEach((key, value) -> REPORT.setSystemInfo(key.toUpperCase(Locale.ROOT), value));
    }

    public static String getReportDir() { return BASE_DIR; }
    // TestNG reports some failures and skips (for example after a setup failure) without calling onTestStart first.
    // Create the report node then, so the outcome is recorded instead of the listener failing with a NullPointerException.
    private static void ensureNode(ITestResult result) {
        if (NODE.get() == null) {
            ExtentTest test = REPORT.createTest(result.getMethod().getMethodName());
            NODE.set(test);
            setCurrentTestNode(test);
        }
    }

    public static ExtentTest getCurrentTestNode() { return NODE.get(); }
    public static String getReportBaseDir() { return BASE_DIR; }
    public static ExtentReports getExtentInstance() { return REPORT; }
    public static void setCurrentTestNode(ExtentTest test) {
        NODE.set(test);
        LAST_ACTIVE_NODE = test;
    }
}
