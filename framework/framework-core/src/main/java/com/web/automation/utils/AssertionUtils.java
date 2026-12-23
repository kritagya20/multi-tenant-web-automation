package com.web.automation.utils;

import com.web.automation.utils.logger.LoggerUtils;
import org.testng.Assert;

public class AssertionUtils {

    private AssertionUtils() {
        // Private constructor for utility class
    }

    public static void assertDoubleWithDelta(Object actual, Object expected, double delta, String message) {
        if (actual == null || expected == null) {
            Assert.fail(message + " - One of the values is null. Actual: " + actual + ", Expected: " + expected);
        }

        try {
            double actualVal = parseDoubleSafe(actual);
            double expectedVal = parseDoubleSafe(expected);

            LoggerUtils.debugger(message + " -> Comparing Actual: " + actualVal + " with Expected: " + expectedVal + " (Delta: " + delta + ")");
            Assert.assertEquals(actualVal, expectedVal, delta, message);

        } catch (NumberFormatException e) {
            Assert.fail(message + " - Failed to parse values as doubles. Actual: " + actual + ", Expected: " + expected);
        }
    }

    /**
     * Asserts that two numerical values are equal within a default delta of 1.0.
     */
    public static void assertDoubleWithDelta(Object actual, Object expected, String message) {
        assertDoubleWithDelta(actual, expected, 1.0, message);
    }

    private static double parseDoubleSafe(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return Double.parseDouble(String.valueOf(value).trim());
    }
}
