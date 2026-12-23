package com.web.automation.api.capture;

import java.util.Map;

/**
 * A curl command that repeats a captured call, for reproducing a failure by hand. Built from the redacted capture, so
 * masked header values ("****1a2b") must be replaced with real ones before running it.
 */
public final class CurlCommand {

    private static final int MAX_CHARS = 4000;

    private CurlCommand() {
    }

    public static String of(ApiCall call) {
        StringBuilder curl = new StringBuilder("curl -X ").append(call.method()).append(' ').append(quote(call.url()));
        for (Map.Entry<String, String> header : call.requestHeaders().entrySet()) {
            curl.append(" \\\n  -H ").append(quote(header.getKey() + ": " + header.getValue()));
        }
        if (call.requestBody() != null && !call.requestBody().isBlank()) {
            curl.append(" \\\n  -d ").append(quote(call.requestBody()));
        }
        return Redaction.truncate(curl.toString(), MAX_CHARS);
    }

    // POSIX shell single quotes; an embedded quote becomes '\''
    static String quote(String text) {
        return "'" + (text == null ? "" : text.replace("'", "'\\''")) + "'";
    }
}
