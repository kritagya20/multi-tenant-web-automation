package com.web.automation.reporting.analytics;

import com.web.automation.reporting.json.models.ApiModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Bounds how many {@link ApiModel} entries a single test keeps in the run JSON, so one chatty end-to-end test (which can
 * make hundreds of XHR/Fetch calls) cannot inflate the report. Error and slow calls are the diagnostically useful ones,
 * so they are kept first; the remaining budget is then filled with the other calls in original call order.
 *
 * <p>The result is a hard cap — {@code kept.size() <= cap} always — and preserves the original order of whatever it
 * keeps, so the Excel step/API trace and any waterfall view stay correct. {@code observed} is the number of calls seen
 * before capping and {@code truncated} says whether anything was dropped, so the report is honest about truncation.</p>
 */
public final class ApiCallBudget {

    /** Cap used when no run is bound (a report finalized after the last {@code <test>} block ended). */
    public static final int WITHOUT_RUN_CAP = 120;

    private ApiCallBudget() {
    }

    /** The capped call list plus how many were observed and whether any were dropped. */
    public static final class Result {
        public final List<ApiModel> kept;
        public final int observed;
        public final boolean truncated;

        Result(List<ApiModel> kept, int observed, boolean truncated) {
            this.kept = kept;
            this.observed = observed;
            this.truncated = truncated;
        }
    }

    /**
     * Applies the cap. {@code cap <= 0} means unlimited. Null entries are dropped and not counted. When capping is
     * needed, error and slow calls are kept first (up to the cap), then the remaining budget is filled with the other
     * calls in call order; the output is always in original order.
     */
    public static Result apply(List<ApiModel> calls, int cap) {
        List<ApiModel> clean = new ArrayList<>();
        if (calls != null) {
            for (ApiModel call : calls) {
                if (call != null) {
                    clean.add(call);
                }
            }
        }
        int observed = clean.size();
        if (cap <= 0 || observed <= cap) {
            return new Result(clean, observed, false);
        }

        boolean[] keep = new boolean[observed];
        int kept = 0;
        // Pass 1: the diagnostically useful calls (error or slow), in order, up to the cap.
        for (int i = 0; i < observed && kept < cap; i++) {
            ApiModel call = clean.get(i);
            if (call.isError || call.isSlow) {
                keep[i] = true;
                kept++;
            }
        }
        // Pass 2: fill the remaining budget with the other calls, in order.
        for (int i = 0; i < observed && kept < cap; i++) {
            if (!keep[i]) {
                keep[i] = true;
                kept++;
            }
        }

        List<ApiModel> result = new ArrayList<>(kept);
        for (int i = 0; i < observed; i++) {
            if (keep[i]) {
                result.add(clean.get(i));
            }
        }
        return new Result(result, observed, true);
    }
}
