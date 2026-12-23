package com.web.automation.api.report;

import com.web.automation.api.capture.ApiCall;
import com.web.automation.api.capture.ApiCallLog;
import com.web.automation.api.client.ApiSettings;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.reporting.evidence.TestEvidence;
import com.web.automation.reporting.json.models.ApiModel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts REST calls into the same report as browser-captured calls: each test's calls become {@link ApiModel} entries
 * (type "REST") of that test, and at suite end every call is written to the API workbook. Registered through
 * ServiceLoader; does nothing on threads that made no REST call.
 */
public final class ApiEvidence implements TestEvidence {

    public static final String TYPE = ApiModel.TYPE_REST;

    @Override
    public List<ApiModel> collectApiCalls() {
        List<ApiCall> calls = ApiCallLog.currentThread();
        if (calls.isEmpty()) {
            return List.of();
        }
        int slowThresholdMs = slowThresholdMs();
        List<ApiModel> models = new ArrayList<>(calls.size());
        for (ApiCall call : calls) {
            models.add(toModel(call, slowThresholdMs));
        }
        return models;
    }

    @Override
    public void afterTest() {
        ApiCallLog.clearCurrentThread();
    }

    @Override
    public void onSuiteFinish(Path reportDir) {
        ApiWorkbook.writeOnce(reportDir, ApiCallLog.suite());
    }

    static ApiModel toModel(ApiCall call, int slowThresholdMs) {
        ApiModel model = new ApiModel();
        model.url = call.url();
        model.method = call.method().name();
        model.statusCode = call.statusCode();
        model.durationMs = call.durationMs();
        model.type = TYPE;
        model.timestamp = call.startedAt();
        model.isError = call.isError();
        model.isSlow = slowThresholdMs > 0 && call.durationMs() > slowThresholdMs;
        model.responseMessage = responseMessage(call);
        model.correlationId = call.correlationId() == null ? "-" : call.correlationId();
        return model;
    }

    // The failure reason, the API message, or the body of an error response; null for a quiet success
    private static String responseMessage(ApiCall call) {
        if (call.failure() != null) {
            return call.failure();
        }
        if (call.message() != null) {
            return call.message();
        }
        return call.isError() ? call.responseBody() : null;
    }

    // Threshold of the calling thread's run; 0 (no slow flag) when no run is bound
    private static int slowThresholdMs() {
        RunContext run = RunContextHolder.currentOrNull();
        if (run == null) {
            return 0;
        }
        return run.config().requireInt(ApiSettings.SLOW_THRESHOLD);
    }
}
