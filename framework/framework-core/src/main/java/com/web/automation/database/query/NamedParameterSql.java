package com.web.automation.database.query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns SQL with named parameters ({@code :name}) into JDBC SQL with {@code ?} markers and the ordered values to bind.
 *
 * <p>Only {@code :name} in executable code is a parameter: occurrences inside string literals, quoted identifiers,
 * dollar-quoted bodies and comments are left alone, as is the {@code ::type} cast. A name used twice binds twice.
 * A literal {@code ?} in code (the PostgreSQL JSON operator) is escaped as {@code ??} so JDBC does not read it as a marker.
 * A {@link Collection} value expands to one marker per element, for {@code IN (:ids)}; an empty collection becomes
 * {@code NULL}, so the {@code IN} matches nothing. Values are never spliced into the SQL text.</p>
 */
public final class NamedParameterSql {

    /** Executable SQL and the values for its markers, in order. A value is a String or null. */
    public record Statement(String sql, List<String> values) {

        public Statement {
            values = Collections.unmodifiableList(new ArrayList<>(values));
        }
    }

    private NamedParameterSql() {
    }

    // Parameter names in order of first use, ignoring literals and comments
    public static Set<String> parameterNames(String sql) {
        Set<String> names = new LinkedHashSet<>();
        SqlScanner.scan(sql, new SqlScanner.Visitor() {
            @Override
            public int code(String text, int index) {
                int end = nameEnd(text, index);
                if (end > 0) {
                    names.add(text.substring(index + 1, end));
                    return end - index;
                }
                return skipCast(text, index);
            }

            @Override
            public void opaque(String text, int start, int end) {
            }
        });
        return names;
    }

    /**
     * Builds the executable statement.
     *
     * @param bindings name to value; a value is a String, null, or a Collection of values for a list
     * @throws IllegalArgumentException when the SQL uses a parameter that has no binding (all are listed)
     */
    public static Statement prepare(String sql, Map<String, ?> bindings) {
        List<String> missing = new ArrayList<>();
        for (String name : parameterNames(sql)) {
            if (!bindings.containsKey(name)) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("SQL parameter(s) " + missing + " have no value. Bind them with SqlLoader.bind(...).");
        }
        StringBuilder out = new StringBuilder(sql.length());
        List<String> values = new ArrayList<>();
        SqlScanner.scan(sql, new SqlScanner.Visitor() {
            @Override
            public int code(String text, int index) {
                int end = nameEnd(text, index);
                if (end > 0) {
                    appendMarkers(out, values, bindings.get(text.substring(index + 1, end)));
                    return end - index;
                }
                char c = text.charAt(index);
                if (c == '?') {
                    out.append("??");
                    return 1;
                }
                int cast = skipCast(text, index);
                out.append(text, index, index + cast);
                return cast;
            }

            @Override
            public void opaque(String text, int start, int end) {
                out.append(text, start, end);
            }
        });
        return new Statement(out.toString(), values);
    }

    // Readable SQL with each parameter replaced by its quoted value; for logs only, never for execution
    public static String render(String sql, Map<String, ?> bindings) {
        StringBuilder out = new StringBuilder(sql.length());
        SqlScanner.scan(sql, new SqlScanner.Visitor() {
            @Override
            public int code(String text, int index) {
                int end = nameEnd(text, index);
                if (end > 0) {
                    String name = text.substring(index + 1, end);
                    if (!bindings.containsKey(name)) {
                        out.append(text, index, end);
                    } else if (bindings.get(name) instanceof Collection<?> list) {
                        out.append(list.isEmpty() ? "NULL" : String.join(", ", list.stream().map(NamedParameterSql::quote).toList()));
                    } else {
                        out.append(quote(bindings.get(name)));
                    }
                    return end - index;
                }
                int cast = skipCast(text, index);
                out.append(text, index, index + cast);
                return cast;
            }

            @Override
            public void opaque(String text, int start, int end) {
                out.append(text, start, end);
            }
        });
        return out.toString();
    }

    private static String quote(Object value) {
        return value == null ? "NULL" : "'" + value.toString().replace("'", "''") + "'";
    }

    private static void appendMarkers(StringBuilder out, List<String> values, Object value) {
        if (value instanceof Collection<?> collection) {
            if (collection.isEmpty()) {
                out.append("NULL");
                return;
            }
            boolean first = true;
            for (Object element : collection) {
                out.append(first ? "?" : ", ?");
                values.add(element == null ? null : element.toString());
                first = false;
            }
            return;
        }
        out.append('?');
        values.add(value == null ? null : value.toString());
    }

    // End index of ":name" starting at index, or -1 when index does not start a parameter
    private static int nameEnd(String text, int index) {
        if (text.charAt(index) != ':' || index + 1 >= text.length()) {
            return -1;
        }
        if (index > 0) {
            char before = text.charAt(index - 1);
            if (before == ':' || Character.isLetterOrDigit(before) || before == '_') {
                return -1;
            }
        }
        char first = text.charAt(index + 1);
        if (!(Character.isLetter(first) || first == '_')) {
            return -1;
        }
        int end = index + 2;
        while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) {
            end++;
        }
        return end;
    }

    // "::" is a cast and both colons are consumed together; anything else is one character
    private static int skipCast(String text, int index) {
        return text.startsWith("::", index) ? 2 : 1;
    }
}
