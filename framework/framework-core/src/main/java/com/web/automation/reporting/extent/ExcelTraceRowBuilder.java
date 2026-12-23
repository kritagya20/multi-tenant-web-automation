package com.web.automation.reporting.extent;

import com.web.automation.reporting.analytics.InsightsGenerator;
import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.reporting.json.models.StepModel;
import com.web.automation.reporting.json.models.TestModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the "Step & API Execution Trace" rows for TestSummary.xlsx.
 *
 * <p>Each API call appears exactly once, under the step it fired in (via {@link ApiModel#stepIndex}). A step with no
 * calls produces a single "None" row; calls that completed before the first step (or beyond the last) get their own
 * grouping row. This replaces the old steps × apiCalls cartesian (which repeated every call under every step), so the
 * sheet is both correct and far smaller. The column layout is unchanged.</p>
 */
public class ExcelTraceRowBuilder {

    private ExcelTraceRowBuilder() {
    }

    public static List<String[]> buildTraceRows(TestModel t, String testId, String dataSetStr) {
        List<String[]> rows = new ArrayList<>();

        // Group the test's calls by the step they occurred in.
        Map<Integer, List<ApiModel>> callsByStep = new HashMap<>();
        if (t.apiCalls != null) {
            synchronized (t.apiCalls) {
                for (ApiModel api : t.apiCalls) {
                    if (api != null) {
                        callsByStep.computeIfAbsent(api.stepIndex, k -> new ArrayList<>()).add(api);
                    }
                }
            }
        }

        int stepCount = t.steps == null ? 0 : t.steps.size();

        // Calls that completed before the first logged step.
        List<ApiModel> preStep = callsByStep.get(-1);
        if (preStep != null) {
            for (ApiModel api : preStep) {
                rows.add(apiRow(testId, t.name, dataSetStr, 0, "(before first step)", "INFO", api));
            }
        }

        if (stepCount == 0) {
            // No steps: still surface any calls (all land under stepIndex -1 above); nothing more to do.
            return rows;
        }

        int stepNum = 1;
        for (int i = 0; i < stepCount; i++) {
            StepModel step = t.steps.get(i);
            List<ApiModel> calls = callsByStep.get(i);
            if (calls == null || calls.isEmpty()) {
                rows.add(noApiRow(testId, t.name, dataSetStr, stepNum, step));
            } else {
                for (ApiModel api : calls) {
                    rows.add(apiRow(testId, t.name, dataSetStr, stepNum, step.name, step.status, api));
                }
            }
            stepNum++;
        }

        // Defensive: any calls whose stepIndex points beyond the serialized step list.
        for (Map.Entry<Integer, List<ApiModel>> e : callsByStep.entrySet()) {
            if (e.getKey() >= stepCount) {
                for (ApiModel api : e.getValue()) {
                    rows.add(apiRow(testId, t.name, dataSetStr, stepNum, "(other API calls)", "INFO", api));
                }
            }
        }

        return rows;
    }

    private static String[] apiRow(String testId, String testName, String dataSetStr, int stepNum,
                                   String stepName, String stepStatus, ApiModel api) {
        String alert = api.isError ? "FAILED"
                : api.isSlow ? "SLOW RESPONSE (" + String.format("%.0f", api.durationMs) + "ms)" : "PASS";
        String apiTypeStr = api.type != null ? api.type : "XHR";
        String displayMsg = (api.responseMessage != null && !api.responseMessage.isBlank())
                ? InsightsGenerator.formatLogOrErrorMessage(api.responseMessage)
                : "OK";
        String correlationId = (api.correlationId != null && !api.correlationId.isBlank()) ? api.correlationId : "N/A";

        return new String[]{
                testId,
                testName,
                dataSetStr,
                stepLabel(stepNum),
                stepName,
                stepStatus,
                api.url,
                String.valueOf(api.statusCode),
                String.format("%.2f", api.durationMs),
                displayMsg,
                apiTypeStr,
                alert,
                correlationId
        };
    }

    private static String[] noApiRow(String testId, String testName, String dataSetStr, int stepNum, StepModel step) {
        String alert = "PASSED".equalsIgnoreCase(step.status) ? "PASS" : "FAILED";
        return new String[]{
                testId,
                testName,
                dataSetStr,
                stepLabel(stepNum),
                step.name,
                step.status,
                "None",
                "N/A",
                "N/A",
                "N/A",
                "N/A",
                alert,
                "N/A"
        };
    }

    private static String stepLabel(int stepNum) {
        return stepNum <= 0 ? "Pre" : "Step " + stepNum;
    }
}
