package com.web.automation.api.validator;

import com.web.automation.api.capture.Redaction;
import com.web.automation.utils.logger.LoggerUtils;
import io.restassured.response.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks a response against a {@link ValidationRule}. Every expectation is checked and all violations are reported in
 * one AssertionError, together with the status and the start of the (redacted) body, so one failure shows everything.
 */
public final class ApiValidator {

    private static final int BODY_PREVIEW_CHARS = 500;

    private ApiValidator() {
    }

    public static void validate(Response response, ValidationRule rule) {
        List<String> violations = violations(response.getStatusCode(), response.asString(), response.getTime(), rule);
        if (!violations.isEmpty()) {
            throw new AssertionError("API response failed " + violations.size() + " check(s):\n - " + String.join("\n - ", violations)
                    + "\nStatus: " + response.getStatusCode() + "\nBody: " + Redaction.truncate(Redaction.body(response.asString()), BODY_PREVIEW_CHARS));
        }
        LoggerUtils.pass("API response checks passed (HTTP " + response.getStatusCode() + ")");
    }

    // The violated expectations, empty when the response meets the rule
    static List<String> violations(int status, String body, long timeMs, ValidationRule rule) {
        List<String> violations = new ArrayList<>();
        if (!rule.allowedStatusCodes().isEmpty() && !rule.allowedStatusCodes().contains(status)) {
            violations.add("status " + status + " is not one of " + rule.allowedStatusCodes());
        }
        if (rule.disallowedStatusCodes().contains(status)) {
            violations.add("status " + status + " is disallowed");
        }
        String text = body == null ? "" : body;
        for (String required : rule.requiredTexts()) {
            if (!text.contains(required)) {
                violations.add("required text not found: '" + required + "'");
            }
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String forbidden : rule.forbiddenTexts()) {
            if (lower.contains(forbidden.toLowerCase(Locale.ROOT))) {
                violations.add("forbidden text found: '" + forbidden + "'");
            }
        }
        if (rule.maxResponseTimeMs() != null && timeMs > rule.maxResponseTimeMs()) {
            violations.add("response time " + timeMs + " ms exceeds " + rule.maxResponseTimeMs() + " ms");
        }
        if (rule.minResponseTimeMs() != null && timeMs < rule.minResponseTimeMs()) {
            violations.add("response time " + timeMs + " ms is below " + rule.minResponseTimeMs() + " ms");
        }
        return violations;
    }
}
