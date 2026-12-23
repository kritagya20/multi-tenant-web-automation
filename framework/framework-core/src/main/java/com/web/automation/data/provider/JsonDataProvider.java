package com.web.automation.data.provider;

import com.web.automation.data.fallback.JsonFileDataProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import org.testng.annotations.DataProvider;

import java.lang.reflect.Method;

/**
 * Runs a test once per entry of the {@code cases} list in its section of the class data file
 * ({@code @Test(dataProvider = "jsonCases", dataProviderClass = JsonDataProvider.class)}). Each run gets one case as
 * {@link TestData}; the run is named "[Row n]" in the report.
 */
public final class JsonDataProvider {

    private JsonDataProvider() {
    }

    @DataProvider(name = "jsonCases")
    public static Object[][] cases(Method method) {
        Class<?> type = method.getDeclaringClass();
        JSONObject section = JsonFileDataProvider.getTestData(type.getSimpleName(), method.getName(), type.getPackageName());
        String where = JsonFileDataProvider.expectedPath(type.getSimpleName(), type.getPackageName()) + " [" + method.getName() + "]";
        if (section == null) {
            throw new IllegalStateException("No test data for " + method.getName() + ": expected a section in " + where + ".");
        }
        JSONArray cases = section.optJSONArray("cases");
        if (cases == null || cases.isEmpty()) {
            throw new IllegalStateException("The section of " + method.getName() + " in " + where + " has no \"cases\" list.");
        }
        Object[][] rows = new Object[cases.length()][1];
        for (int i = 0; i < cases.length(); i++) {
            JSONObject row = new JSONObject(cases.getJSONObject(i).toString());
            row.put("_row", i + 1);
            rows[i][0] = new TestData(row);
        }
        return rows;
    }
}