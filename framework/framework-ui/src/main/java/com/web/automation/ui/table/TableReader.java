package com.web.automation.ui.table;

import com.web.automation.ui.actions.ElementStateQueries;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.Assert;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import com.web.automation.utils.AssertionUtils;

// Generic table reader - works for any screen whose TableData class provides a column definition list.
public class TableReader {

    private final List<TableColumnDefinition> columns;

    // Receives the list of column definitions built by the screen's TableData class
    public TableReader(List<TableColumnDefinition> columns) {
        this.columns = columns;

    }

    // Reads all defined columns from the UI and returns a header-to-value map.
    public Map<String, String> getRowData() {
        Map<String, String> data = new LinkedHashMap<>();
        for (TableColumnDefinition column : columns) {
            String value = safeRead(column);
            data.put(column.header(), value);
        }
        return data;
    }

    // Reads and logs all columns - use during test development when expected values are not yet known
    public void printTableData(String tableName) {
        Map<String, String> data = getRowData();
        LoggerUtils.bold(tableName + " table data (" + data.size() + " columns):");

        data.forEach((header, value) -> {
            String displayValue;

            if ("[READ ERROR]".equals(value)) {
                displayValue = "[READ ERROR]";
            } else if (value == null || value.trim().isEmpty()) {
                displayValue = "No data displayed";
            } else {
                displayValue = value;
            }

            LoggerUtils.info(header + " displayed: " + displayValue);
        });
    }

    // Reads all columns, logs everything, then asserts only columns present in expectedData.
    public void verifyTableData(Map<String, String> expectedData) {
        Map<String, String> actualData = getRowData();

        LoggerUtils.debugger("Asserting " + expectedData.size() + " column(s):");
        LoggerUtils.bold("Verifying Table Data");
        expectedData.forEach((header, expectedValue) -> {
            if (!actualData.containsKey(header)) {
                Assert.fail("Column '" + header + "' not found in definitions. " + "Available: " + actualData.keySet());
            }
            // Remove leading code in brackets

            String actualValue = actualData.get(header);
            actualValue = actualValue.replaceFirst("^\\([^)]*\\)\\s*", "").trim();
            if (actualValue.contains("(")) {
                actualValue = actualValue.substring(0, actualValue.indexOf('(')).trim();
            }

            String cleanActualValue = actualValue.replace("₹", "").trim();
            Assert.assertEquals( cleanActualValue.toLowerCase().trim(), expectedValue.toLowerCase().trim(),
                    "[TableReader] Mismatch on '" + header + "': expected='"
                            + expectedValue + "', actual='" + actualValue + "'"
            );

            LoggerUtils.info( header + " verified: " + actualValue);
        });
    }

    // Reads all columns, logs everything, then asserts only columns present in expectedData.
    // Allows providing a map of specific deltas for individual columns. Columns not in this map must match exactly.
    public void verifyTableData(Map<String, String> expectedData, Map<String, Double> allowedDeltas) {
        Map<String, String> actualData = getRowData();

        LoggerUtils.debugger("Asserting " + expectedData.size() + " column(s) with opt-in deltas:");
        LoggerUtils.bold("Verifying Table Data");
        expectedData.forEach((header, expectedValue) -> {
            if (!actualData.containsKey(header)) {
                Assert.fail("Column '" + header + "' not found in definitions. " + "Available: " + actualData.keySet());
            }
            // Remove leading code in brackets

            String actualValue = actualData.get(header);
            actualValue = actualValue.replaceFirst("^\\([^)]*\\)\\s*", "").trim();
            if (actualValue.contains("(")) {
                actualValue = actualValue.substring(0, actualValue.indexOf('(')).trim();
            }

            String cleanActualValue = actualValue.replace("₹", "").replace(",", "").trim();
            String cleanExpectedValue = expectedValue.replace("₹", "").replace(",", "").trim();

            if (allowedDeltas != null && allowedDeltas.containsKey(header)) {
                double currentDelta = allowedDeltas.get(header);
                try {
                    // Attempt to compare as numerical values with delta
                    double actualDouble = Double.parseDouble(cleanActualValue);
                    double expectedDouble = Double.parseDouble(cleanExpectedValue);
                    AssertionUtils.assertDoubleWithDelta(actualDouble, expectedDouble, currentDelta, "[TableReader] Mismatch on '" + header + "'");
                    LoggerUtils.info( header + " verified (with delta " + currentDelta + "): " + actualValue);
                } catch (NumberFormatException e) {
                    // Fallback to exact string match if they aren't numbers
                    Assert.assertEquals( cleanActualValue.toLowerCase(), cleanExpectedValue.toLowerCase(),
                            "[TableReader] Mismatch on '" + header + "': expected='"
                                    + expectedValue + "', actual='" + actualValue + "'"
                    );
                    LoggerUtils.info( header + " verified: " + actualValue);
                }
            } else {
                // Exact string match for everything else
                Assert.assertEquals( cleanActualValue.toLowerCase(), cleanExpectedValue.toLowerCase(),
                        "[TableReader] Mismatch on '" + header + "': expected='"
                                + expectedValue + "', actual='" + actualValue + "'"
                );
                LoggerUtils.info( header + " verified: " + actualValue);
            }
        });
    }

    // Returns true/false instead of failing the test.
    public boolean compareTableData(Map<String, String> expectedData) {

        AtomicBoolean allMatched = new AtomicBoolean(true);

        Map<String, String> actualData = getRowData();

        LoggerUtils.debugger("Asserting " + expectedData.size() + " column(s):");
        expectedData.forEach((header, expectedValue) -> {
            if (!actualData.containsKey(header)) {
                Assert.fail("Column '" + header + "' not found in definitions. " + "Available: " + actualData.keySet());
            }

            String actualValue = actualData.get(header);
            String cleanExpectedValue = actualValue.replace("₹", "");
            boolean isMatched = expectedValue.trim().equalsIgnoreCase(cleanExpectedValue.trim());
            LoggerUtils.info( header + " || Expected: " + expectedValue + " || Actual: " + actualValue + " || Match: " + isMatched );

            if (!isMatched) { allMatched.set(false); }
        });

        return allMatched.get();
    }

    // Reads and logs only the specified columns without asserting anything
    public void printColumns(String... headers) {
        Map<String, String> data = getRowData();
        for (String header : headers) {
            String value = data.getOrDefault(header, "[COLUMN NOT DEFINED]");
            LoggerUtils.info(header + " displayed: " + value);
        }
    }
    // Reads a single cell safely - returns a placeholder instead of crashing if the element is stale or missing
    private String safeRead(TableColumnDefinition column) {
        try {
            String value = ElementStateQueries.getText(column.cellElement());
            return value == null || value.trim().isEmpty() ? "" : value;
        } catch (Exception e) {
            LoggerUtils.warn("[TableReader] Could not read '" + column.header() + "': " + e.getMessage());
            return "[READ ERROR]";
        }
    }
}