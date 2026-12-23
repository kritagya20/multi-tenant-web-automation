package com.web.automation.utils;

import com.web.automation.utils.logger.LoggerUtils;
import org.testng.Assert;

import java.util.Map;

/**
 * Assertions on a database row (a {@code Map<String,Object>} returned by {@code DatabaseAccessor.getRow(...)}) against
 * expected values. One place for the messages, so every module reads the same.
 *
 * <p><b>Conventions.</b>
 * <ul>
 *   <li>A success is one {@link LoggerUtils#info} line, {@code <table>.<column> verified from DB: <value>}, the shape
 *       {@link Verify} and the UI actions use ({@code <label> <verb>: <value>}). Callers must not log it again.</li>
 *   <li>A failure reads {@code <table>.<column> mismatch in DB: expected '<e>' but was '<a>'}.</li>
 *   <li>A {@code null} expected value or an absent column is "nothing to assert" and is skipped, so a caller can pass
 *       a partly filled expectation. {@link #requireRow} and {@link #assertColumnPresent} fail when what they guard is
 *       missing.</li>
 *   <li>Text is compared trimmed and ignoring case. Numbers are compared by value ("100" equals "100.00").</li>
 * </ul>
 *
 * <p>Call statically; never instantiate.
 */
public final class DbAssertions {

    private DbAssertions() {}

    // Fails when the row is null or empty, so a missing record gives a clear message instead of a later NullPointerException.
    public static void requireRow(Map<String, Object> row, String context) {
        Assert.assertFalse(row == null || row.isEmpty(), "no row found in DB for " + context);
        LoggerUtils.info("row found in DB for " + context);
    }

    // Asserts a text column equals the expected value, trimmed and ignoring case.
    public static void assertColumnEquals(Map<String, Object> row, String tableLabel, String column, String expected) {
        if (expected == null || row == null || !row.containsKey(column)) {
            return;
        }
        String actual = str(row.get(column));
        Assert.assertTrue(expected.trim().equalsIgnoreCase(actual.trim()),
                tableLabel + "." + column + " mismatch in DB: expected '" + expected + "' but was '" + actual + "'");
        LoggerUtils.info(tableLabel + "." + column + " verified from DB: " + actual);
    }

    // Asserts a numeric column equals the expected value within a tolerance (so "100" matches "100.00").
    public static void assertColumnNumericEquals(Map<String, Object> row, String tableLabel, String column, String expected) {
        if (expected == null || row == null || !row.containsKey(column)) {
            return;
        }
        Object actual = row.get(column);
        AssertionUtils.assertDoubleWithDelta(actual, expected, 0.001, tableLabel + "." + column + " mismatch in DB");
        LoggerUtils.info(tableLabel + "." + column + " verified from DB: " + actual);
    }

    /**
     * Asserts a boolean "active flag" column matches an Active/Inactive status label ("Active" is true, anything else
     * false). Skipped when {@code expectedStatus} is {@code null} or the column is absent.
     *
     * @param activeColumn   the boolean column name, e.g. {@code "is_active"}
     * @param expectedStatus the UI status label, e.g. {@code "Active"} / {@code "Inactive"}
     */
    public static void assertActiveFlag(Map<String, Object> row, String tableLabel, String activeColumn, String expectedStatus) {
        if (expectedStatus == null || row == null || !row.containsKey(activeColumn)) {
            return;
        }
        boolean expectedActive = "Active".equalsIgnoreCase(expectedStatus.trim());
        boolean actualActive = Boolean.parseBoolean(str(row.get(activeColumn)).trim());
        Assert.assertEquals(actualActive, expectedActive,
                tableLabel + "." + activeColumn + " mismatch in DB: expected " + expectedActive
                        + " (status '" + expectedStatus + "') but was " + actualActive);
        LoggerUtils.info(tableLabel + "." + activeColumn + " verified from DB: " + actualActive + " (status " + expectedStatus + ")");
    }

    // Asserts a column is present and not blank in the row.
    public static void assertColumnPresent(Map<String, Object> row, String tableLabel, String column) {
        boolean present = row != null && row.containsKey(column) && !str(row.get(column)).trim().isEmpty();
        Assert.assertTrue(present, tableLabel + "." + column + " must be present in DB but was blank or absent");
        LoggerUtils.info(tableLabel + "." + column + " verified present from DB: " + str(row.get(column)));
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
