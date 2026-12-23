package com.web.automation.data.provider;

import com.web.automation.data.manager.TestDataManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class TestDataProvider {

    private TestDataProvider() {
    }

    /**
     * The data of the running test method, naming its file so the test shows where its data comes from:
     * {@code TestDataProvider.fromFile("CreateVendorTest.json")}. The name is a check, not a choice: the file is still
     * the test class's own ({@code testData/<tenant>_<app>/<feature>/<ClassName>.json}), and a name that is not that file
     * fails, so a copied test can never read another class's data. A longer tail is accepted too
     * ({@code "contact/ContactTest.json"}).
     */
    public static TestData fromFile(String fileName) {
        requireOwnFile(fileName);
        return get();
    }

    // Like fromFile(fileName), for a file whose section holds a "cases" list: the entry whose "case" is caseName
    public static TestData fromFile(String fileName, String caseName) {
        requireOwnFile(fileName);
        return get(caseName);
    }

    private static void requireOwnFile(String fileName) {
        String expected = TestDataManager.expectedFile();
        if (expected == null) {
            throw new IllegalStateException("[TestDataProvider] fromFile(\"" + fileName + "\") was called outside a running test method.");
        }
        String named = fileName == null ? "" : fileName.trim().replace('\\', '/');
        if (named.isEmpty() || !(expected.equals(named) || expected.endsWith("/" + named))) {
            throw new IllegalStateException("[TestDataProvider] This test's data file is " + expected + ", but the test names \""
                    + fileName + "\". A test reads only its own class's file; fix the name in fromFile(...).");
        }
    }

    // Returns test data for a specific case name from the loaded script data
    public static TestData get(String caseName) {

        JSONObject scriptData = TestDataManager.getTestDataFromContext();

        if (scriptData == null) {
            throw new IllegalStateException(missing());
        }

        JSONObject caseJson = extractCase(scriptData, caseName);

        return new TestData(caseJson);
    }

    // Returns test data when only a single case is present (no caseName required)
    public static TestData get() {

        JSONObject scriptData = TestDataManager.getTestDataFromContext();

        if (scriptData == null) {
            throw new IllegalStateException(missing());
        }

        JSONArray cases = scriptData.optJSONArray("cases");

        // If "cases" array exists, give the error
        if (cases != null && cases.length() > 0) {
            String message = "[TestDataProvider] " + TestDataManager.expectedLocation() + " has a \"cases\" list ("
                    + caseNames(cases) + "): read it with fromFile(\"<ClassName>.json\", caseName) or get(caseName).";
            LoggerUtils.error(message);
            throw new RuntimeException(message);
        }

        return new TestData(scriptData);
    }

    private static String missing() {
        return "[TestDataProvider] No test data for this test. Expected a section named after the test method in " + TestDataManager.expectedLocation() + ".";
    }

    // Extracts and returns the matching case JSON object based on case name
    private static JSONObject extractCase(JSONObject scriptData, String caseName) {

        JSONArray cases = scriptData.optJSONArray("cases");

        if (cases == null) {
            throw new RuntimeException("[TestDataProvider] " + TestDataManager.expectedLocation() + " has no \"cases\" list, so case '"
                    + caseName + "' cannot be chosen: add a \"cases\" list with {\"case\": \"" + caseName + "\", ...}, or read the section with fromFile(\"<ClassName>.json\").");
        }

        for (int i = 0; i < cases.length(); i++) {
            JSONObject obj = cases.getJSONObject(i);

            if (caseName.equalsIgnoreCase(obj.optString("case"))) {
                return obj;
            }
        }

        throw new RuntimeException("[TestDataProvider] Case '" + caseName + "' not found in " + TestDataManager.expectedLocation()
                + ". Cases there: " + caseNames(cases) + ".");
    }

    // The "case" names of a cases list, for error messages
    private static String caseNames(JSONArray cases) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < cases.length(); i++) {
            JSONObject entry = cases.optJSONObject(i);
            names.add(entry == null ? "?" : entry.optString("case", "?"));
        }
        return String.join(", ", names);
    }
}