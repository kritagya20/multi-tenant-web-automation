package com.web.automation.core.execution;

import java.util.HashMap;
import java.util.Map;

public final class ExecutionContext {

    public static final ThreadLocal<Map<String, String>> CONTEXT = ThreadLocal.withInitial(HashMap::new);

    private ExecutionContext() {}

    // Put String value
    public static void put(String key, String value) {
        if (key != null && value != null && !value.isBlank()) {
            CONTEXT.get().put(key.toLowerCase(), value.toLowerCase());
        }
    }

    // Put boolean value
    public static void set(String key, boolean value) {
        CONTEXT.get().put(key.toLowerCase(), String.valueOf(value));
    }

    // Get raw string value
    public static String get(String key) {
        if (key == null) return null;
        return CONTEXT.get().get(key.toLowerCase());
    }

    // Get boolean safely
    public static boolean getBoolean(String key) {
        String value = get(key);
        return value != null && value.equalsIgnoreCase("true");
    }

    // Remove single key
    public static void remove(String key) {
        if (key != null) {
            CONTEXT.get().remove(key.toLowerCase());
        }
    }

    // Get entire context
    public static Map<String, String> getAll() {
        return CONTEXT.get();
    }

    // Check if context empty
    public static boolean isEmpty() {
        return CONTEXT.get().isEmpty();
    }

    // Clear entire thread context
    public static void clear() {
        CONTEXT.remove();
    }

    // Stores the run id of the execution
    public static void setRunId(String runId) {
        CONTEXT.get().put("run_id", runId);
    }

    // Returns current test run id
    public static String getRunId() {
        return CONTEXT.get().get("run_id");
    }

}