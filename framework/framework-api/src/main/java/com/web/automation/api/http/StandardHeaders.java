package com.web.automation.api.http;

/**
 * Header names that are part of HTTP itself or of the framework's own call tracing. Tenant- or backend-specific headers
 * (device tokens, location ids) never belong here; they are defined by the tenant's {@code ApiAuthProvider}.
 */
public final class StandardHeaders {

    private StandardHeaders() {
    }

    public static final String ACCEPT = "Accept";
    public static final String CONTENT_TYPE = "Content-Type";
    public static final String AUTHORIZATION = "Authorization";

    /** Sent with every call (a new UUID per call) so a backend log line can be found from the report. */
    public static final String CORRELATION_ID = "X-Correlation-Id";

    public static final String JSON = "application/json";

    // "Bearer <token>"
    public static String bearer(String token) {
        return "Bearer " + token;
    }
}
