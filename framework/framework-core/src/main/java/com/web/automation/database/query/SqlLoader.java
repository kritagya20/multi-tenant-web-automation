package com.web.automation.database.query;

import com.web.automation.database.storage.TestStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A SQL text (from a {@code .sql} file on the classpath or inline) plus the values of its {@code :name} parameters.
 *
 * <p>Values are sent as bound parameters (see {@link NamedParameterSql}); they are never spliced into the SQL, so a quote
 * in test data cannot change the query. {@link #build()} still renders a readable SQL string, for logs only.</p>
 */
public final class SqlLoader {

    private final String rawSql;
    private final String origin;
    private final Map<String, Object> bindings = new LinkedHashMap<>();

    private SqlLoader(String rawSql, String origin) {
        this.rawSql = stripSqlComments(rawSql).trim();
        this.origin = origin;
    }

    /**
     * Removes {@code --} line comments and {@code /* *}{@code /} block comments, but never inside single-quoted string
     * literals, so a comment line cannot leak into the logged/rendered SQL and a {@code :name} or {@code --} written
     * inside a comment cannot be mistaken for a bind parameter or a statement terminator. A doubled {@code ''} inside a
     * string is kept as an escaped quote. An unterminated block comment is dropped to the end of the text.
     */
    static String stripSqlComments(String sql) {
        if (sql == null || sql.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(sql.length());
        int n = sql.length();
        int i = 0;
        boolean inString = false;
        while (i < n) {
            char c = sql.charAt(i);
            char next = i + 1 < n ? sql.charAt(i + 1) : '\0';
            if (inString) {
                out.append(c);
                if (c == '\'') {
                    if (next == '\'') { out.append(next); i += 2; continue; } // escaped quote, stay in string
                    inString = false;
                }
                i++;
                continue;
            }
            if (c == '\'') { inString = true; out.append(c); i++; continue; }
            if (c == '-' && next == '-') {                 // line comment: drop to end of line (keep the newline)
                i += 2;
                while (i < n && sql.charAt(i) != '\n' && sql.charAt(i) != '\r') i++;
                continue;
            }
            if (c == '/' && next == '*') {                  // block comment: drop through the closing */
                i += 2;
                while (i + 1 < n && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) i++;
                i = Math.min(n, i + 2);
                out.append(' ');                            // keep a token boundary
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    // Loads a SQL file from the classpath of the calling module, e.g. "queries/inward/find_latest_grn.sql"
    public static SqlLoader load(String classpathPath) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = SqlLoader.class.getClassLoader();
        }
        try (InputStream input = cl.getResourceAsStream(classpathPath)) {
            if (input == null) {
                throw new RuntimeException("[SqlLoader] SQL file not found on classpath: '" + classpathPath + "'. "
                        + "Make sure the file exists in src/test/resources/" + classpathPath);
            }
            SqlLoader loader = new SqlLoader(new String(input.readAllBytes(), StandardCharsets.UTF_8), classpathPath);
            if (loader.rawSql.isBlank()) {
                throw new RuntimeException("[SqlLoader] '" + classpathPath + "' contains no SQL after removing comments.");
            }
            return loader;
        } catch (IOException e) {
            throw new RuntimeException("[SqlLoader] Failed to load: " + classpathPath, e);
        }
    }

    // SQL given inline instead of from a file
    public static SqlLoader of(String sql) {
        return new SqlLoader(sql, "inline SQL");
    }

    // Binds :paramName to a text value; null binds SQL NULL
    public SqlLoader bind(String paramName, String value) {
        bindings.put(requireName(paramName), value);
        return this;
    }

    // Binds :paramName to a list for IN (:paramName); an empty list matches nothing
    public SqlLoader bindList(String paramName, Collection<?> values) {
        bindings.put(requireName(paramName), new ArrayList<>(values));
        return this;
    }

    // Binds :paramName to the value stored in TestStore under storeKey (fails when the key is missing)
    public SqlLoader bindFromStore(String paramName, String storeKey) {
        return bind(paramName, TestStore.get(storeKey));
    }

    // Binds :paramName to the TestStore value, or to defaultValue when the key is missing
    public SqlLoader bindFromStoreOrDefault(String paramName, String storeKey, String defaultValue) {
        String storeValue = TestStore.getOrNull(storeKey);
        return bind(paramName, storeValue != null ? storeValue : defaultValue);
    }

    // The executable statement: SQL with ? markers and the ordered values (fails when a parameter is unbound)
    public NamedParameterSql.Statement toStatement() {
        try {
            return NamedParameterSql.prepare(rawSql, bindings);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("[SqlLoader] " + origin + ": " + e.getMessage(), e);
        }
    }

    // A readable rendering with values quoted in place, for logs and error messages only; never executed
    public String build() {
        return NamedParameterSql.render(rawSql, bindings);
    }

    // The SQL before binding
    public String rawSql() {
        return rawSql;
    }

    // Where the SQL came from: the classpath path or "inline SQL"
    public String origin() {
        return origin;
    }

    private static String requireName(String paramName) {
        if (paramName == null || paramName.isBlank()) {
            throw new IllegalArgumentException("[SqlLoader] parameter name must not be blank");
        }
        return paramName.startsWith(":") ? paramName.substring(1) : paramName;
    }
}
