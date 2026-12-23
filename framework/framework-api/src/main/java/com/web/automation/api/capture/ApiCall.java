package com.web.automation.api.capture;

import com.web.automation.api.http.HttpMethod;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What one REST call sent and received, already redacted (see {@link Redaction}). Built by the client for every call,
 * including calls that failed before a response arrived ({@code statusCode} 0 and {@code failure} set).
 *
 * @param testId          report id of the test that made the call, or {@code null} for calls outside a test (setup)
 * @param service         configured service name, e.g. "orders"
 * @param pathTemplate    endpoint path template, e.g. "/api/v1/orders/{id}"
 * @param url             full URL as sent, including the query string
 * @param message         the response's "message" (plus "errors" when present), or null
 * @param correlationId   the id the backend returned for the call, or the one the framework sent
 * @param failure         why no response arrived (connection refused, timeout), or null
 */
public record ApiCall(String testId, Instant startedAt, HttpMethod method, String service, String pathTemplate, String url,
                      Map<String, String> requestHeaders, String requestBody, int statusCode, Map<String, String> responseHeaders,
                      String responseBody, String message, long durationMs, String correlationId, boolean authenticated,
                      String failure) {

    public ApiCall {
        requestHeaders = Collections.unmodifiableMap(new LinkedHashMap<>(requestHeaders));
        responseHeaders = Collections.unmodifiableMap(new LinkedHashMap<>(responseHeaders));
    }

    // True when no response arrived or the status is 4xx/5xx. Whether that is a defect depends on the test (negative tests expect it).
    public boolean isError() {
        return statusCode == 0 || statusCode >= 400;
    }

    // "GET /api/v1/orders/{id}" for summaries
    public String label() {
        return method + " " + pathTemplate;
    }
}
