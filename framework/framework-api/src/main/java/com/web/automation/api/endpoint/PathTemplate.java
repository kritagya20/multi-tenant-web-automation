package com.web.automation.api.endpoint;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Placeholders of an endpoint path such as {@code /orders/{id}}. Values are encoded by the HTTP client when sent. */
public final class PathTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^/{}]+)}");

    private PathTemplate() {
    }

    // Placeholder names in order of appearance, without duplicates
    public static List<String> placeholders(String path) {
        Set<String> names = new LinkedHashSet<>();
        Matcher matcher = PLACEHOLDER.matcher(path);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return List.copyOf(names);
    }

    // Fails unless the values cover every placeholder exactly: no missing, extra or null value
    public static void requireComplete(String path, Map<String, ?> values) {
        List<String> expected = placeholders(path);
        List<String> missing = new ArrayList<>();
        for (String name : expected) {
            if (values.get(name) == null) {
                missing.add(name);
            }
        }
        List<String> unknown = new ArrayList<>();
        for (String name : values.keySet()) {
            if (!expected.contains(name)) {
                unknown.add(name);
            }
        }
        if (!missing.isEmpty() || !unknown.isEmpty()) {
            throw new IllegalArgumentException("Path parameters do not match '" + path + "': "
                    + (missing.isEmpty() ? "" : "missing " + missing)
                    + (!missing.isEmpty() && !unknown.isEmpty() ? ", " : "")
                    + (unknown.isEmpty() ? "" : "unknown " + unknown) + ". Expected exactly " + expected + ".");
        }
    }
}
