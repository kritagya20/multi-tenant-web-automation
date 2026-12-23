package com.web.automation.data.provider;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.web.automation.utils.logger.LoggerUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

// Generic wrapper over JSONObject (core abstraction)
public class TestData {

    // snake_case JSON keys onto camelCase fields; an unknown key fails (see as(...))
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

    private final JSONObject data;

    // Initializes TestData wrapper with underlying JSONObject data
    public TestData(JSONObject data) {
        this.data = data != null ? data : new JSONObject();
    }

    // Returns String value for key or null if missing
    public String getString(String key) {
        return getString(key, null);
    }

    public String getString(String key, String defaultValue) {
        String value = data.optString(key, defaultValue);

        if (value == null) {
            return null;
        }
        LoggerUtils.debugger("Fetched from json " + key + ": " + value);

        return value.trim();
    }

    /**
     * Returns the string value from JSON if present and non-null (preserving empty strings ""),
     * or returns the fallback value using ternary evaluation when the key is null.
     */
    public String getOr(String key, String fallback) {
        String val = getString(key, null);
        return val != null ? val : fallback;
    }

    /**
     * Returns the string value from JSON if present and non-null (preserving empty strings ""),
     * or lazily computes the fallback value via Supplier when the key is null (dynamic factory generation).
     */
    public String getOr(String key, Supplier<String> fallbackSupplier) {
        String val = getString(key, null);
        return val != null ? val : (fallbackSupplier != null ? fallbackSupplier.get() : null);
    }

    //Checks if a key was explicitly declared in the JSON (even if null or empty).
    public boolean hasKey(String key) {
        return data != null && data.has(key);
    }

    /**
     * Checks if a key was explicitly set to null in the JSON ("key": null).
     * Returns true ONLY if key exists and is null. Returns false if key is missing or non-null.
     */
    public boolean isNull(String key) {
        return data != null && data.has(key) && data.isNull(key);
    }

    // Checks if a key is completely absent/missing from the JSON.
    public boolean isMissing(String key) {
        return data == null || !data.has(key);
    }

    /**
     * Retrieves a string with strict schema validation:
     * - Throws IllegalArgumentException if the key is MISSING from JSON.
     * - Returns null if the key was explicitly declared as null ("key": null).
     * - Returns the string value (or "") if declared as non-null.
     */
    public String getStrictString(String key) {
        if (isMissing(key)) {
            throw new IllegalArgumentException("JSON Schema Error: Key '" + key + "' is MISSING from test data! " +
                    "Every form field must be explicitly declared in JSON. " +
                    "Set '\"" + key + "\": null' for dynamic generation, or '\"" + key + "\": \"\"' for empty string.");
        }
        if (data.isNull(key)) {
            return null;
        }
        return data.getString(key).trim();
    }

    /**
     * Validates that all specified keys are explicitly declared in the JSON file.
     * Allows keys to have null, empty, or populated values, but fails if any key is missing.
     */
    public void requireKeysDeclared(String... keys) {
        List<String> missing = new ArrayList<>();
        for (String key : keys) {
            if (isMissing(key)) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Missing required JSON schema fields: " + missing +
                    ". All fields must be declared in JSON (use null for dynamic, '' for empty).");
        }
    }

    // Returns int value for key or 0 if missing
    public int getInt(String key) {
        return data.optInt(key, 0);
    }

    public int getInt(String key, int defaultValue) {
        return data.optInt(key, defaultValue);
    }

    //Boolean
    public boolean getBoolean(String key) {
        return data.optBoolean(key, false);
    }

    // Returns nested TestData object wrapper for key
    public TestData getObject(String key) {
        JSONObject obj = data.optJSONObject(key);
        return new TestData(obj);
    }

    // Returns list of strings for specified array key
    public List<String> getArray(String key) {
        List<String> list = new ArrayList<>();

        JSONArray arr = data.optJSONArray(key);
        if (arr == null) return list;

        for (int i = 0; i < arr.length(); i++) {
            Object obj = arr.get(i);

            if (obj instanceof JSONObject) {
                list.add(obj.toString());
            } else {
                list.add(String.valueOf(obj));
            }
        }

        return list;
    }

    // Returns tabular list of string fields for specified array key
    public List<List<String>> getList(String key, String... fields) {
        List<List<String>> result = new ArrayList<>();

        JSONArray arr = data.optJSONArray(key);
        if (arr == null) return result;

        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);

            List<String> row = new ArrayList<>();
            for (String field : fields) {
                row.add(obj.optString(field));
            }

            result.add(row);
        }

        return result;
    }


    public List<Map<String, Object>> getMapList(String key) {

        List<Map<String, Object>> result = new ArrayList<>();

        JSONArray arr = data.optJSONArray(key);

        if (arr == null) {
            return result;
        }

        for (int i = 0; i < arr.length(); i++) {

            JSONObject obj = arr.optJSONObject(i);

            if (obj == null) {
                continue;
            }

            Map<String, Object> map = new LinkedHashMap<>();

            for (String field : obj.keySet()) {

                Object value = obj.get(field);

                map.put(
                        field,
                        value == JSONObject.NULL ? null : value
                );
            }

            result.add(map);
        }

        return result;
    }

    // Validates that required keys exist and are non-null in data
    public void require(String... keys) {
        List<String> missing = new ArrayList<>();

        for (String key : keys) {
            if (!data.has(key) || data.isNull(key)) {
                missing.add(key);
            }
        }

        if (!missing.isEmpty()) {
            throw new RuntimeException("Missing required fields: " + missing);
        }
    }

    // Returns underlying raw JSONObject
    public JSONObject raw() {
        return data;
    }

    /**
     * The section as an object of {@code type}: each JSON key fills the field of the same name in snake_case
     * ({@code "first_name"} -> {@code firstName}; a field with another JSON name says so with {@code @JsonProperty}).
     * {@code null} stays null and {@code ""} stays empty, exactly as declared. Keys that belong to the test rather than to
     * the object (e.g. {@code location_name}) are listed in {@code notFields}; any other key the type does not have fails,
     * so a misspelled key is reported instead of silently ignored.
     */
    public <T> T as(Class<T> type, String... notFields) {
        JSONObject fields = new JSONObject(data.toString());
        for (String key : notFields) {
            fields.remove(key);
        }
        try {
            return OBJECT_MAPPER.readValue(fields.toString(), type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Test data cannot be read as " + type.getSimpleName() + ": " + e.getOriginalMessage(), e);
        }
    }

    // Returns clean Java Map of business data keys excluding metadata
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        if (data == null) return map;
        for (String key : data.keySet()) {
            if (!key.startsWith("_")) {
                Object val = data.get(key);
                map.put(key, val == JSONObject.NULL ? null : val);
            }
        }
        return map;
    }

    // Returns human-readable dataset summary including Excel source metadata if present
    public String getSummaryString() {
        String source = data.optString("_source", null);
        String file = data.optString("_file", null);
        String sheet = data.optString("_sheet", null);
        int row = data.optInt("_row", -1);

        Map<String, Object> dataMap = toMap();

        if ("Excel".equalsIgnoreCase(source) && file != null && sheet != null && row > 0) {
            return String.format("Excel: %s | Sheet: %s | Row: %d | Data: %s", file, sheet, row, dataMap);
        } else {
            return String.format("Data: %s", dataMap);
        }
    }

    @Override
    public String toString() {
        return getSummaryString();
    }

    /**
     * A copy in which each static dropdown named in {@code optionsByKey} (JSON key -> the options the screen offers)
     * holds the value to select:
     * <ul>
     *   <li>a value: kept, and selected as written;</li>
     *   <li>{@code ""}: kept, the dropdown is left unselected;</li>
     *   <li>{@code null}: one of the options picked at random (logged).</li>
     * </ul>
     * Keys the JSON does not declare, and every other field, are copied unchanged.
     */
    public TestData resolveDropdowns(Map<String, List<String>> optionsByKey) {
        JSONObject resolved = new JSONObject(data.toString());
        for (Map.Entry<String, List<String>> dropdown : optionsByKey.entrySet()) {
            String key = dropdown.getKey();
            if (data.has(key) && data.isNull(key)) {
                List<String> options = dropdown.getValue();
                String picked = options.get(ThreadLocalRandom.current().nextInt(options.size()));
                LoggerUtils.info("Dropdown '" + key + "' value is null: picked '" + picked + "' at random from " + options);
                resolved.put(key, picked);
            }
        }
        return new TestData(resolved);
    }
}
