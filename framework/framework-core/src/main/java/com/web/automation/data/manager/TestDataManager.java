package com.web.automation.data.manager;

import com.web.automation.data.fallback.JsonFileDataProvider;
import com.web.automation.database.storage.TestStore;
import org.json.JSONObject;

import java.lang.reflect.Method;

// Holds the test data of the running test method (per thread) and the hand-off between tests (TestStore)
public class TestDataManager {

    private static final ThreadLocal<JSONObject> TEST_DATA_CACHE = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_LOCATION = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_FILE = new ThreadLocal<>();

    private TestDataManager() {
    }

    // Loads the data of the test method from its class file; a test without data simply has none
    public static void initializeTestRun(Method testMethod) {
        clearTestDataCache();
        if (testMethod == null) {
            return;
        }
        Class<?> type = testMethod.getDeclaringClass();
        String file = JsonFileDataProvider.expectedPath(type.getSimpleName(), type.getPackageName());
        CURRENT_FILE.set(file);
        CURRENT_LOCATION.set(file + " [" + testMethod.getName() + "]");
        JSONObject data = JsonFileDataProvider.getTestData(type.getSimpleName(), testMethod.getName(), type.getPackageName());
        if (data != null) {
            TEST_DATA_CACHE.set(data);
        }
    }

    // The data of the running test, or null when it has none
    public static JSONObject getTestDataFromContext() {
        return TEST_DATA_CACHE.get();
    }

    // Where the data of the running test is expected: "testData/<folder>/<feature>/<Class>.json [method]"
    public static String expectedLocation() {
        return CURRENT_LOCATION.get();
    }

    // The data file of the running test: "testData/<folder>/<feature>/<Class>.json"; null outside a test
    public static String expectedFile() {
        return CURRENT_FILE.get();
    }

    // Clears the data of the current thread
    public static void clearTestDataCache() {
        TEST_DATA_CACHE.remove();
        CURRENT_LOCATION.remove();
        CURRENT_FILE.remove();
    }

    // Saves a value for later tests of the suite run
    public static boolean putSharedData(String key, String value) {
        TestStore.put(key, value);
        return true;
    }

    // A value saved by an earlier test of the suite run
    public static String getSharedValue(String key) {
        return TestStore.get(key);
    }
}