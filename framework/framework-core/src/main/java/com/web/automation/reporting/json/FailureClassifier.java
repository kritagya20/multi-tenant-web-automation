package com.web.automation.reporting.json;

import com.web.automation.core.config.SecretText;
import com.web.automation.reporting.json.models.ApiModel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;

public class FailureClassifier {

    private FailureClassifier() {    }

    // Strict backend-failure category. When ANY API call captured during a test returns HTTP 500,
    // the failure is authoritatively attributed to the backend — regardless of how the exception
    // (or absence of one) would otherwise classify. This is a hard, non-negotiable signal.
    public static final String BACKEND_SERVER_ERROR_500 = "BACKEND_SERVER_ERROR_500";

    private static final Map<String, String> PATTERNS = new LinkedHashMap<>();

    static {
        // ===== SPECIFIC DOM & INTERACTION ISSUES (Evaluated first to catch underlying root cause inside TimeoutExceptions) =====
        PATTERNS.put("element click intercepted", "ELEMENT_NOT_INTERACTABLE");
        PATTERNS.put("element is not clickable", "ELEMENT_NOT_INTERACTABLE");
        PATTERNS.put("element not interactable", "ELEMENT_NOT_INTERACTABLE");
        PATTERNS.put("other element would receive the click", "ELEMENT_NOT_INTERACTABLE");

        PATTERNS.put("stale element reference", "STALE_ELEMENT_REFERENCE");

        PATTERNS.put("no such element", "ELEMENT_NOT_FOUND");
        PATTERNS.put("unable to locate element", "ELEMENT_NOT_FOUND");
        PATTERNS.put("element not found", "ELEMENT_NOT_FOUND");
        PATTERNS.put("element was not found in dom", "ELEMENT_NOT_FOUND");

        PATTERNS.put("no such frame", "FRAME_NOT_FOUND");
        PATTERNS.put("no such window", "WINDOW_NOT_FOUND");

        // ===== WAIT DIAGNOSTIC DETAILS (WaitFactory root-cause messages - evaluated before generic WAIT_TIMEOUT below) =====
        PATTERNS.put("is visible but disabled", "ELEMENT_DISABLED");
        PATTERNS.put("exists in dom but is not visible", "ELEMENT_NOT_VISIBLE");

        // ===== ASSERTION / TEST LOGIC =====
        PATTERNS.put("assert", "ASSERTION_FAILURE");
        PATTERNS.put("expected:", "ASSERTION_FAILURE");
        PATTERNS.put("comparison failure", "ASSERTION_FAILURE");

        // ===== BUSINESS / ASYNC JOB PROCESSING (e.g. LP job polling - evaluated before generic WAIT_TIMEOUT below) =====
        PATTERNS.put("job failed for", "JOB_PROCESSING_FAILURE");
        PATTERNS.put("timeout after", "JOB_PROCESSING_TIMEOUT");
        PATTERNS.put("thread interrupted", "THREAD_INTERRUPTED");

        // ===== WAIT / SYNCHRONIZATION ISSUES =====
        PATTERNS.put("timeout", "WAIT_TIMEOUT");
        PATTERNS.put("timed out", "WAIT_TIMEOUT");
        PATTERNS.put("expected condition failed", "WAIT_TIMEOUT");
        PATTERNS.put("waiting for visibility", "WAIT_TIMEOUT");
        PATTERNS.put("waiting for element", "WAIT_TIMEOUT");

        // ===== BROWSER / DRIVER ISSUES =====
        PATTERNS.put("session not created", "BROWSER_SESSION_NOT_CREATED");
        PATTERNS.put("chrome not reachable", "BROWSER_CRASH");
        PATTERNS.put("disconnected: not connected to devtools", "BROWSER_CRASH");
        PATTERNS.put("failed to create session", "BROWSER_SESSION_NOT_CREATED");

        PATTERNS.put("this version of chromedriver", "DRIVER_VERSION_MISMATCH");
        PATTERNS.put("driver version", "DRIVER_VERSION_MISMATCH");
        PATTERNS.put("driver not initiali", "DRIVER_NOT_INITIALIZED");

        // ===== PAGE LOAD ISSUES =====
        PATTERNS.put("page load timeout", "PAGE_LOAD_TIMEOUT");
        PATTERNS.put("page load timed out", "PAGE_LOAD_TIMEOUT");

        // ===== NETWORK / ENVIRONMENT =====
        PATTERNS.put("connection refused", "NETWORK_ISSUE");
        PATTERNS.put("connection reset", "NETWORK_ISSUE");
        PATTERNS.put("connection timed out", "NETWORK_ISSUE");
        PATTERNS.put("unable to connect", "NETWORK_ISSUE");
        PATTERNS.put("network error", "NETWORK_ISSUE");

        // ===== AUTH / ACCESS =====
        PATTERNS.put("authentication failed", "PERMISSION_ISSUE");
        PATTERNS.put("access denied", "PERMISSION_ISSUE");
        PATTERNS.put("unauthorized", "PERMISSION_ISSUE");
        PATTERNS.put("forbidden", "PERMISSION_ISSUE");

        // ===== DATABASE / TEST DATA STORE (framework-core DB helpers) =====
        PATTERNS.put("failed to get application db connection", "DB_CONNECTION_FAILURE");
        PATTERNS.put("failed to get db connection", "DB_CONNECTION_FAILURE");
        PATTERNS.put("db connection permission is not granted", "DB_CONNECTION_FAILURE");
        PATTERNS.put("query execution failed", "DB_QUERY_EXECUTION_FAILURE");

        // ===== TEST DATA / INPUT =====
        PATTERNS.put("invalid argument", "TEST_DATA_ISSUE");
        PATTERNS.put("invalid input", "TEST_DATA_ISSUE");
        PATTERNS.put("invalid test data", "TEST_DATA_ISSUE");
        PATTERNS.put("multiple cases found in the single test script id", "TEST_DATA_ISSUE");
        PATTERNS.put("no data found for sql", "TEST_DATA_ISSUE");
        PATTERNS.put("not found or is null in sql", "TEST_DATA_ISSUE");
        PATTERNS.put("query not found:", "TEST_DATA_ISSUE");
        PATTERNS.put("key not found:", "TEST_DATA_ISSUE");

        // ===== FILE / RESOURCE =====
        PATTERNS.put("file not found", "RESOURCE_NOT_FOUND");
        PATTERNS.put("no such file", "RESOURCE_NOT_FOUND");
        PATTERNS.put("cannot find file", "RESOURCE_NOT_FOUND");

        // ===== DOCKER / INFRASTRUCTURE =====
        PATTERNS.put("container not running", "INFRASTRUCTURE_FAILURE");
        PATTERNS.put("docker daemon", "INFRASTRUCTURE_FAILURE");
        PATTERNS.put("unable to start container", "INFRASTRUCTURE_FAILURE");

        // ===== MEMORY / SYSTEM =====
        PATTERNS.put("outofmemory", "SYSTEM_RESOURCE_ISSUE");
        PATTERNS.put("heap space", "SYSTEM_RESOURCE_ISSUE");
    }

    public static String classify(Throwable t) {
        if (t == null) return "UNKNOWN_ERROR";

        // First check nested cause if available (e.g. ElementClickInterceptedException wrapped inside TimeoutException)
        if (t.getCause() != null) {
            String causeCategory = matchPattern(t.getCause().getMessage());
            if (!"UNKNOWN_ERROR".equals(causeCategory) && !"WAIT_TIMEOUT".equals(causeCategory)) {
                return causeCategory;
            }
        }

        String directCategory = matchPattern(t.getMessage());
        if (!"UNKNOWN_ERROR".equals(directCategory)) {
            return directCategory;
        }

        // Fallback: some exception types are unambiguous regardless of message wording
        // (e.g. TestNG's Assert.* failures format as "<msg> expected [X] but found [Y]" -
        // no "assert" or "expected:" substring - so message matching alone can't catch them).
        return classifyByType(t);
    }

    private static String matchPattern(String message) {
        if (message == null) return "UNKNOWN_ERROR";
        String msg = message.toLowerCase();

        for (Map.Entry<String, String> entry : PATTERNS.entrySet()) {
            if (msg.contains(entry.getKey())) {
                return entry.getValue();
            }
        }

        return "UNKNOWN_ERROR";
    }

    private static String classifyByType(Throwable t) {
        Throwable cause = t.getCause();

        if (t instanceof AssertionError || cause instanceof AssertionError) {
            return "ASSERTION_FAILURE";
        }
        if (cause instanceof InterruptedException) {
            return "THREAD_INTERRUPTED";
        }
        if (isDependencyClasspathError(t) || isDependencyClasspathError(cause)) {
            return "DEPENDENCY_CLASSPATH_ISSUE";
        }
        if (t instanceof IllegalArgumentException || t instanceof IllegalStateException
                || cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
            return "TEST_DATA_ISSUE";
        }

        return "UNKNOWN_ERROR";
    }

    private static boolean isDependencyClasspathError(Throwable t) {
        return t instanceof NoSuchMethodError
                || t instanceof NoSuchFieldError
                || t instanceof NoClassDefFoundError
                || t instanceof ClassNotFoundException;
    }

    // The longest failure message kept for reports (run JSON, insights.html, TestSummary.xlsx); same cap as skip reasons
    static final int MESSAGE_LIMIT = 500;

    // Returns the category and the first line of the error message, cut only beyond MESSAGE_LIMIT characters. Not masked:
    // the masker treats any "...key": "..." pair as a secret and would hide hints such as "search_key": "<name>".
    public static String[] classifyWithMessage(Throwable t) {
        String category = classify(t);
        String msg = (t != null && t.getMessage() != null)
                ? t.getMessage().lines().findFirst().orElse("").trim()
                : "No message";
        return new String[]{category, SecretText.truncate(msg, MESSAGE_LIMIT)};
    }

    // ===================== STRICT BACKEND (HTTP 500) ANALYSIS =====================

    /**
     * Scans the API calls captured during a test and returns the FIRST call that returned HTTP 500.
     * A 500 is the backend telling us it broke — this is treated as a definitive backend failure,
     * never a test/environment issue. Returns {@code null} when no 500 was observed.
     */
    public static ApiModel findServerError500(List<ApiModel> apiCalls) {
        if (apiCalls == null || apiCalls.isEmpty()) return null;
        for (ApiModel api : apiCalls) {
            if (api != null && api.statusCode == 500) {
                return api;
            }
        }
        return null;
    }

    /** True when at least one captured API call returned HTTP 500. */
    // Calls the test did not send itself (browser traffic). A REST call's status is the test's own business: an API test may
    // expect a 500, so only browser calls can turn a passed test into a backend failure.
    public static List<ApiModel> capturedByBrowser(List<ApiModel> apiCalls) {
        if (apiCalls == null) {
            return List.of();
        }
        synchronized (apiCalls) {
            return apiCalls.stream().filter(api -> api != null && !ApiModel.TYPE_REST.equals(api.type)).collect(Collectors.toList());
        }
    }

    public static boolean hasServerError500(List<ApiModel> apiCalls) {
        return findServerError500(apiCalls) != null;
    }

    /**
     * API-context-aware classification. This is STRICT: if any captured API call returned HTTP 500,
     * the failure is classified as {@link #BACKEND_SERVER_ERROR_500} and the captured backend error
     * object (status line + response payload + correlation id) is returned as the message — this takes
     * precedence over any exception-based classification. Only when no 500 is present does it fall back
     * to the standard throwable-based classification.
     *
     * @return {@code [category, message]}
     */
    public static String[] classifyWithApiContext(Throwable t, List<ApiModel> apiCalls) {
        ApiModel serverError = findServerError500(apiCalls);
        if (serverError != null) {
            return new String[]{BACKEND_SERVER_ERROR_500, describeServerError(serverError)};
        }
        return classifyWithMessage(t);
    }

    /**
     * Builds a human-readable description of a backend 500 error for the Extent report / JSON model.
     * Includes the endpoint, HTTP status, the captured error object (response payload) and correlation id.
     */
    public static String describeServerError(ApiModel api) {
        if (api == null) return "HTTP 500 (no details captured)";
        String errorObject = (api.responseMessage != null && !api.responseMessage.isBlank())
                ? api.responseMessage.trim()
                : "(empty response body)";
        if (errorObject.length() > 1500) {
            errorObject = errorObject.substring(0, 1500) + "...(truncated)";
        }
        String corr = (api.correlationId != null && !api.correlationId.isBlank()) ? api.correlationId : "-";
        return "HTTP 500 BACKEND FAILURE | endpoint=" + api.url
                + " | correlationId=" + corr
                + " | error=" + errorObject;
    }
}