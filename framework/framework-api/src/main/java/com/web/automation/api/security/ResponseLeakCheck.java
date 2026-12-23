package com.web.automation.api.security;

import java.util.ArrayList;
import java.util.List;

/**
 * Fails when a response body exposes server internals: exception names, stack-trace fields, source file paths or
 * framework namespaces. The REST client runs it on every response while {@code framework.api.responseLeakCheck} is true.
 * Matching is case-sensitive on purpose: {@code "Exception"} is a class-name leak, "exception" in prose is not.
 */
public final class ResponseLeakCheck {

    // Text that should never appear in a response of a production-grade backend
    static final List<String> FORBIDDEN = List.of(
            "\"exception\"", "\"trace\"", "\"file\"", "\"line\"",
            "Exception", "SQLException", "StackTrace",
            "/home/", "/var/", "/vendor/",
            "Symfony\\", "Illuminate\\", "Laravel\\");

    private ResponseLeakCheck() {
    }

    // Every forbidden text found in the body, in list order; empty when the body is clean
    public static List<String> findLeaks(String body) {
        List<String> found = new ArrayList<>();
        if (body == null) {
            return found;
        }
        for (String pattern : FORBIDDEN) {
            if (body.contains(pattern)) {
                found.add(pattern);
            }
        }
        return found;
    }

    // Throws an AssertionError naming every leak and the call it came from
    public static void verify(String callLabel, int statusCode, String body) {
        List<String> leaks = findLeaks(body);
        if (!leaks.isEmpty()) {
            throw new AssertionError("Response of " + callLabel + " (HTTP " + statusCode + ") exposes server internals: " + leaks
                    + ". Turn the check off for a run with framework.api.responseLeakCheck=false only while a backend fix is pending.");
        }
    }
}
