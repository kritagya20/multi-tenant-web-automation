package com.web.automation.api.report;

import com.web.automation.api.capture.ApiCall;
import com.web.automation.api.capture.CurlCommand;
import com.web.automation.reporting.json.RunAggregator;
import com.web.automation.reporting.json.models.TestModel;
import com.web.automation.utils.ExcelUtils;
import com.web.automation.utils.logger.LoggerUtils;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Writes {@code ApiTrace.xlsx} into the report folder: one row per REST call with the redacted request and response,
 * the verdict of the test that made it, and a curl command for every call of a failed test.
 *
 * <p>CALL RESULT: a 4xx/5xx alone is not a defect (negative tests expect it), so calls of passed tests are OK. In a failed
 * test an error response is ERROR, and when the test failed without one, its last call is SUSPECT.</p>
 */
public final class ApiWorkbook {

    public static final String FILE_NAME = "ApiTrace.xlsx";

    static final String[] HEADERS = {
            "SNO", "TEST ID", "TEST STATUS", "CALL RESULT", "METHOD", "SERVICE", "ENDPOINT", "URL", "REQUEST HEADERS", "REQUEST BODY",
            "STATUS", "MESSAGE", "RESPONSE BODY", "RESPONSE HEADERS", "CORRELATION ID", "TIME (ms)", "STARTED AT", "CURL"
    };

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneId.of("Asia/Kolkata"));
    private static final AtomicBoolean WRITTEN = new AtomicBoolean();

    private ApiWorkbook() {
    }

    // Writes the workbook the first time it is called with at least one call (the suite end and the abort hook may both call it)
    static void writeOnce(Path reportDir, List<ApiCall> calls) {
        if (calls.isEmpty() || !WRITTEN.compareAndSet(false, true)) {
            return;
        }
        RunAggregator aggregator = RunAggregator.getInstance();
        List<String[]> rows = rows(calls, testId -> {
            TestModel model = testId == null ? null : aggregator.getTest(testId);
            return model == null ? null : model.status;
        });
        ExcelUtils.exportToExcel(reportDir.toString(), FILE_NAME, "API Trace", HEADERS, rows);
        LoggerUtils.info("API workbook written: " + reportDir.resolve(FILE_NAME) + " (" + calls.size() + " calls)");
    }

    // One row per call; testStatus maps a test id to PASSED/FAILED/SKIPPED or null when unknown
    static List<String[]> rows(List<ApiCall> calls, Function<String, String> testStatus) {
        Map<String, String> statusById = new HashMap<>();
        Map<String, ApiCall> lastCallOfTest = calls.stream().filter(call -> call.testId() != null)
                .collect(Collectors.toMap(ApiCall::testId, call -> call, (first, later) -> later));
        Map<String, Boolean> testHadErrorCall = calls.stream().filter(call -> call.testId() != null)
                .collect(Collectors.toMap(ApiCall::testId, ApiCall::isError, Boolean::logicalOr));

        List<String[]> rows = new ArrayList<>(calls.size());
        int sno = 1;
        for (ApiCall call : calls) {
            String status = call.testId() == null ? "SETUP" : statusById.computeIfAbsent(call.testId(), id -> {
                String value = testStatus.apply(id);
                return value == null ? "UNKNOWN" : value;
            });
            boolean failedTest = "FAILED".equalsIgnoreCase(status);
            String result = callResult(call, failedTest, lastCallOfTest.get(call.testId()) == call,
                    Boolean.TRUE.equals(testHadErrorCall.get(call.testId())));
            rows.add(new String[]{
                    String.valueOf(sno++), orNa(call.testId()), status, result, call.method().name(), call.service(), call.pathTemplate(),
                    call.url(), lines(call.requestHeaders()), orNa(call.requestBody()), String.valueOf(call.statusCode()),
                    orNa(call.failure() != null ? call.failure() : call.message()), orNa(call.responseBody()), lines(call.responseHeaders()),
                    orNa(call.correlationId()), String.valueOf(call.durationMs()), TIMESTAMP.format(call.startedAt()),
                    failedTest ? CurlCommand.of(call) : "NA"
            });
        }
        return rows;
    }

    static String callResult(ApiCall call, boolean failedTest, boolean lastCallOfTest, boolean testHadErrorCall) {
        if (!failedTest) {
            return "OK";
        }
        if (call.isError()) {
            return "ERROR";
        }
        return lastCallOfTest && !testHadErrorCall ? "SUSPECT" : "OK";
    }

    private static String lines(Map<String, String> headers) {
        if (headers.isEmpty()) {
            return "NA";
        }
        return headers.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining("\n"));
    }

    private static String orNa(String value) {
        return value == null || value.isBlank() ? "NA" : value;
    }
}
