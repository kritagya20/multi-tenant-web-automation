package com.web.automation.reporting.analytics;

import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.reporting.json.models.StepModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Assigns each API call to the step it occurred within, by wall-clock timestamp, so a report can nest the backend
 * calls under the step that triggered them — the scenario timeline that lets a reader see the whole story in one place.
 *
 * <p>A call is attributed to the latest step whose timestamp is at or before the call's completion time. A call that
 * completed before the first logged step gets {@code stepIndex = -1} (shown as "before first step"). The flat
 * {@code steps[]} and {@code apiCalls[]} lists stay the single source of truth; only the integer index is added, so
 * nothing is duplicated in the run JSON.</p>
 */
public final class ApiStepCorrelator {

    private ApiStepCorrelator() {
    }

    public static void assign(List<StepModel> steps, List<ApiModel> apiCalls) {
        if (apiCalls == null || apiCalls.isEmpty()) {
            return;
        }

        List<StepModel> snapshot;
        if (steps == null) {
            snapshot = List.of();
        } else {
            synchronized (steps) {
                snapshot = new ArrayList<>(steps);
            }
        }

        long[] stepMillis = new long[snapshot.size()];
        for (int i = 0; i < snapshot.size(); i++) {
            StepModel step = snapshot.get(i);
            stepMillis[i] = (step != null && step.timestamp != null) ? step.timestamp.toEpochMilli() : Long.MIN_VALUE;
        }

        synchronized (apiCalls) {
            for (ApiModel api : apiCalls) {
                if (api == null) {
                    continue;
                }
                if (api.timestamp == null) {
                    api.stepIndex = -1;
                    continue;
                }
                long callMillis = api.timestamp.toEpochMilli();
                int index = -1;
                for (int i = 0; i < stepMillis.length; i++) {
                    if (stepMillis[i] != Long.MIN_VALUE && stepMillis[i] <= callMillis) {
                        index = i;
                    }
                }
                api.stepIndex = index;
            }
        }
    }
}
