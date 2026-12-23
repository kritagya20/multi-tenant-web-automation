package com.web.automation.database.dialect;

import com.web.automation.core.config.model.DbConnectionSpec;

import java.util.Map;
import java.util.Properties;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * PostgreSQL (pgjdbc driver) — the only database engine the framework supports. Stateless; one shared instance.
 * A configured {@code databases.<name>.type} or a JDBC URL that is not PostgreSQL fails fast through
 * {@link #forType(String)} / {@link #forJdbcUrl(String)}.
 */
public final class PostgresDialect {

    public static final String TYPE = "postgres";

    private static final PostgresDialect INSTANCE = new PostgresDialect();

    // Session setting names are GUC names such as "app.tenant_id"
    private static final Pattern SETTING_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");

    private PostgresDialect() {
    }

    // The dialect for databases.<name>.type, or an error naming the only supported type
    public static PostgresDialect forType(String type) {
        if (!TYPE.equalsIgnoreCase(type)) {
            throw new IllegalArgumentException("Unsupported database type '" + type + "'. Supported: " + TYPE + ".");
        }
        return INSTANCE;
    }

    // The dialect for a JDBC URL, or an error for a non-PostgreSQL URL
    public static PostgresDialect forJdbcUrl(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:postgresql:")) {
            String scheme = jdbcUrl == null ? "null" : jdbcUrl.replaceAll("^(jdbc:[^:/]+).*", "$1");
            throw new IllegalArgumentException("No database dialect accepts JDBC URLs starting with '" + scheme
                    + "'. Supported type: " + TYPE + ".");
        }
        return INSTANCE;
    }

    // JDBC URL for host, port and database name of the spec
    public String jdbcUrl(DbConnectionSpec spec) {
        return "jdbc:postgresql://" + spec.host() + ":" + spec.port() + "/" + spec.database();
    }

    /**
     * {@code readOnlyMode=always}: read-only also holds for a connection in auto-commit. The pools turn auto-commit off, so each
     * query runs inside BEGIN READ ONLY, which the query itself cannot undo.
     * {@code stringtype=unspecified}: text parameters are sent untyped, so {@code id = ?} with "42" works exactly like the
     * quoted literal {@code id = '42'} the old string-substituting loader produced.
     */
    public Properties connectionProperties() {
        Properties properties = new Properties();
        properties.setProperty("readOnlyMode", "always");
        properties.setProperty("stringtype", "unspecified");
        properties.setProperty("ApplicationName", "multi-tenant-web-automation");
        return properties;
    }

    // One SELECT set_config(name, value, false) per setting; names are validated and values are quoted as literals
    public String sessionInitSql(Map<String, String> sessionSettings) {
        if (sessionSettings == null || sessionSettings.isEmpty()) {
            return null;
        }
        StringJoiner calls = new StringJoiner(", ", "SELECT ", "");
        for (Map.Entry<String, String> setting : new TreeMap<>(sessionSettings).entrySet()) {
            if (!SETTING_NAME.matcher(setting.getKey()).matches()) {
                throw new IllegalArgumentException("Invalid database session setting name '" + setting.getKey()
                        + "'. Use dotted names of letters, digits and underscores, e.g. app.tenant_id.");
            }
            calls.add("set_config(" + literal(setting.getKey()) + ", " + literal(setting.getValue()) + ", false)");
        }
        return calls.toString();
    }

    private static String literal(String value) {
        return "'" + (value == null ? "" : value.replace("'", "''")) + "'";
    }
}
