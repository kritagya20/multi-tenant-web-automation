package com.web.automation.core.execution;

public final class TestIdContext {

    private static final ThreadLocal<String> TEST_ID = new ThreadLocal<>();

    private TestIdContext() {}

    public static void set(String id) {
        TEST_ID.set(id);
    }

    public static String get() {
        return TEST_ID.get();
    }

    public static void clear() {
        TEST_ID.remove();
    }
}
