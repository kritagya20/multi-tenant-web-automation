package com.web.automation.utils;

import com.web.automation.utils.logger.LoggerUtils;
import org.testng.Assert;

/**
 * Shared value-level assertions for UI/data verification, so every platform compares values the same way
 * with the same message shape and the same success log line.
 *
 * <p><b>Why this exists.</b> Tests across modules were asserting the same things three different ways —
 * raw {@code Assert.assertEquals(...)}, ad-hoc {@code assertTrue(numericallyEqual(...), "...")}, and
 * per-module helper classes — producing inconsistent, hard-to-scan reports. {@code Verify} is the single
 * entry point for "does this displayed/returned value match what I expect": labelled, logged, and uniform.
 *
 * <p><b>Conventions (match {@link MessageAssertions} / {@link AssertionUtils}).</b>
 * <ul>
 *   <li>Every method takes a human {@code label} as its first argument; the report reads
 *       {@code "<label> verified: <actual>"} on success and
 *       {@code "<label> mismatch: expected '<e>' but was '<a>'"} on failure.</li>
 *   <li>Text comparisons are trimmed + case-insensitive by default (UI vs source casing differs).</li>
 *   <li>Numeric comparisons strip currency symbols/₹ (which can render as {@code ?}), commas and spaces,
 *       then compare with a small tolerance so {@code "₹3,000"} equals {@code "3000.00"}.</li>
 *   <li>Logging is done here once; callers must not re-log the same assertion (avoids duplicate log noise).</li>
 * </ul>
 *
 * <p>Call statically; never instantiate (utility class, private constructor).
 */
public final class Verify {

    private static final double NUMERIC_TOLERANCE = 0.001;

    private Verify() {
        
    }

    /** Asserts {@code actual} equals {@code expected} as trimmed, case-insensitive text. */
    public static void equalsIgnoreCase(String label, String expected, String actual) {
        String a = actual == null ? "" : actual.trim();
        String e = expected == null ? "" : expected.trim();
        Assert.assertTrue(e.equalsIgnoreCase(a),
                label + " mismatch: expected '" + expected + "' but was '" + actual + "'");
        LoggerUtils.info(label + " verified: " + actual);
    }

    /** Asserts {@code actual} equals {@code expected} as an exact (trimmed) string, case-sensitive. */
    public static void equals(String label, String expected, String actual) {
        String a = actual == null ? "" : actual.trim();
        String e = expected == null ? "" : expected.trim();
        Assert.assertEquals(a, e, label + " mismatch: expected '" + expected + "' but was '" + actual + "'");
        LoggerUtils.info(label + " verified: " + actual);
    }

    /**
     * Asserts two values are numerically equal, ignoring currency symbols, commas and whitespace
     * (e.g. {@code "₹3,000"} equals {@code "3000"}). Use for every monetary/quantity comparison rather than
     * string-comparing a formatted amount.
     */
    public static void numericEquals(String label, String expected, String actual) {
        Double e = toNumber(expected);
        Double a = toNumber(actual);
        Assert.assertTrue(e != null && a != null && Math.abs(e - a) <= NUMERIC_TOLERANCE,
                label + " mismatch: expected '" + expected + "' but was '" + actual + "'");
        LoggerUtils.info(label + " verified: " + actual);
    }

    /** Asserts a value is present (non-null, non-blank) — for fields that must simply be shown. */
    public static void present(String label, String value) {
        Assert.assertTrue(value != null && !value.trim().isEmpty(),
                label + " must be shown but was blank");
        LoggerUtils.info(label + " verified present: " + value);
    }

    /** Asserts a condition is true with a labelled message + success log. */
    public static void isTrue(String label, boolean condition) {
        Assert.assertTrue(condition, label);
        LoggerUtils.info(label + " verified");
    }

    /** Asserts a condition is false with a labelled message + success log. */
    public static void isFalse(String label, boolean condition) {
        Assert.assertFalse(condition, label);
        LoggerUtils.info(label + " verified");
    }

    /** Strips currency symbols/₹/{@code ?}, commas and whitespace, then parses to a Double (null if NaN). */
    private static Double toNumber(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.replaceAll("[₹?,\\s]", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
