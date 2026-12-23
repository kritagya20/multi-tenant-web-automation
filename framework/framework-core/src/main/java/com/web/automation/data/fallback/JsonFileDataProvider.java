package com.web.automation.data.fallback;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.utils.logger.LoggerUtils;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Reads the test data of one test from its own file: {@code testData/<data folder>/<feature>/<ClassName>.json}, where
 * {@code <feature>} is the last segment of the test's package. The file holds one section per test method. This is the only
 * place test data comes from.
 */
public class JsonFileDataProvider {

    private JsonFileDataProvider() {
    }

    /**
     * The data of the method, or null when the class has no file or the file has no section for the method. A file that is
     * not a map of sections (it has a {@code cases} list or plain fields) is the data of every method of the class.
     */
    public static JSONObject getTestData(String className, String methodName, String packageName) {
        String path = expectedPath(className, packageName);
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) cl = JsonFileDataProvider.class.getClassLoader();
        JSONObject file = loadFromResource(cl, path);
        if (file == null) {
            return null;
        }
        if (methodName != null && file.has(methodName)) {
            LoggerUtils.info("Test data loaded from " + path + " [" + methodName + "]");
            return file.getJSONObject(methodName);
        }
        if (isSectionMap(file)) {
            return null;
        }
        LoggerUtils.info("Test data loaded from " + path);
        return file;
    }

    // The resource path the data of a class is read from
    public static String expectedPath(String className, String packageName) {
        String feature = packageName == null ? "" : packageName.substring(packageName.lastIndexOf('.') + 1);
        return "testData/" + dataFolder() + "/" + feature + "/" + className + ".json";
    }

    // A file whose top level holds only objects is a map of test-method sections
    private static boolean isSectionMap(JSONObject file) {
        if (file.isEmpty() || file.has("cases")) {
            return false;
        }
        for (String key : file.keySet()) {
            if (!(file.get(key) instanceof JSONObject)) {
                return false;
            }
        }
        return true;
    }

    // Package-private for its unit test
    static JSONObject loadFromResource(ClassLoader cl, String resourcePath) {
        try (InputStream input = cl.getResourceAsStream(resourcePath)) {
            if (input == null) {
                return null;
            }
            String content = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            try {
                return new JSONObject(content);
            } catch (JSONException e) {
                // A broken file must not look like a missing one: name file and position
                throw new IllegalStateException("Test data file " + resourcePath + " is not valid JSON: " + e.getMessage(), e);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read test data file " + resourcePath + ": " + e.getMessage(), e);
        }
    }

    // The folder under testData/: <tenant>_<app> of the run bound to the calling thread (acme_shop, acme_admin, ...)
    static String dataFolder() {
        RunContext run = RunContextHolder.current();
        return run.identity().tenant().value() + "_" + run.identity().app().value();
    }
}