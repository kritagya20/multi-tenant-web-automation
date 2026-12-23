package com.web.automation.core.execution;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.SkipException;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class TestExecutionValidator {

    // Reads @TestInfo annotation from a test method and converts it into a metadata object
    public static TestMetaData readFromAnnotation(Method testMethod) {

        // Fetch @TestInfo annotation applied on the test method
        TestInfo info = testMethod.getAnnotation(TestInfo.class);

        // Fail fast if annotation is missing because validation depends on it
        if (info == null) {
            LoggerUtils.error("@TestInfo missing on test method: " + testMethod.getName());
            throw new RuntimeException("@TestInfo missing on test method: " + testMethod.getName());
        }

        // Create metadata object to hold all annotation values
        TestMetaData meta = new TestMetaData();

        // Store method name for logging and reporting
        meta.testName = testMethod.getName();

        // Copy individual annotation attributes into metadata
        meta.module = info.module();
        meta.type = info.type();
        meta.severity = info.severity();
        meta.category = info.category();

        // Convert roles array into lowercase set for comparison
        meta.roles = toSet(info.roles());

        // Convert tags array into lowercase set for comparison
        meta.tags = toSet(info.tags());

        // Return populated metadata for validation
        return meta;
    }

    // Converts a String array into a lowercase Set for case-insensitive matching
    private static Set<String> toSet(String[] values) {
        return Arrays.stream(values)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
    }

    // Validates test metadata against runtime filters loaded from TestNG XML
    public static void validate(TestMetaData meta) {

        // Fetch all runtime execution filters (category, type, etc.)
        Map<String, String> filters = ExecutionContext.getAll();

        // If no filters were passed, allow test to execute normally
        if (filters.isEmpty()) {
            return;
        }

        // Validate each supported field individually
        validateField("category", meta.category, meta, filters);
        validateField("type", meta.type, meta, filters);
        validateField("severity", meta.severity, meta, filters);

        validateRolesAndTags(meta, filters);

        // If marked ineligible anywhere, skip execution
        if (!meta.eligible) {
            throw new SkipException(meta.exclusionReason);
        }
    }

    private static void validateField(String fieldName, String testValue, TestMetaData meta, Map<String, String> filters) {

        // Read the corresponding runtime filter value
        String runtimeValue = filters.get(fieldName);

        // If filter was not provided, skip validation for this field
        if (runtimeValue == null || runtimeValue.isBlank()) {
            return;
        }

        // A filter may list several values (severity="critical,major"), like roles and tags; the test must match one of them
        if (!parseFilterValues(runtimeValue).contains(testValue == null ? "" : testValue.trim().toLowerCase())) {

            String reason = fieldName + " mismatch. Expected: " + runtimeValue + ", Found: " + testValue;

            markExcluded(meta, reason);
        }
    }

    private static Set<String> parseFilterValues(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private static void validateRolesAndTags(TestMetaData meta, Map<String, String> filters) {

        if (filters.containsKey("roles") && !filters.get("roles").isBlank()) {

            Set<String> runtimeRoles = parseFilterValues(filters.get("roles"));

            if (meta.roles.stream().noneMatch(runtimeRoles::contains)) {
                markExcluded(meta, "role mismatch. Runtime: " + runtimeRoles + ", Test: " + meta.roles);
            }
        }

        if (filters.containsKey("tags") && !filters.get("tags").isBlank()) {

            Set<String> runtimeTags = parseFilterValues(filters.get("tags"));

            if (meta.tags.stream().noneMatch(runtimeTags::contains)) {
                markExcluded(meta, "Tags mismatch. Runtime: " + runtimeTags + ", Test: " + meta.tags);
            }
        }
    }

    private static void markExcluded(TestMetaData meta, String reason) {

        meta.eligible = false;
        meta.exclusionReasons.add(reason);

        // First failure reason is authoritative
        if (meta.exclusionReason == null) {
            meta.exclusionReason = reason;
        }
    }


}
