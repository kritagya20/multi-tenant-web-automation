package com.web.automation.database.connection;

import com.web.automation.core.config.model.DbConnectionSpec;
import com.web.automation.database.dialect.PostgresDialect;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A database that queries can run against: JDBC URL, credentials, session settings and the engine dialect.
 * Connections to a target come from a shared pool (see {@link DataSourceRegistry}); a target itself holds no connection.
 *
 * <p>Ways to get one:</p>
 * <ul>
 *   <li>{@code Databases.defaultTarget()} / {@code Databases.get("reporting")} for the current run's configured databases</li>
 *   <li>{@link #fromSpec(DbConnectionSpec)} for a spec read from any configuration</li>
 *   <li>{@link #custom(String, String, String)} for a database known only by URL</li>
 * </ul>
 */
public interface DbTarget {

    // Returns the JDBC connection URL for this target.
    String getUrl();

    // Returns the DB username for this target.
    String getUsername();

    // Returns the DB password for this target.
    String getPassword();

    // Session settings as "key=value;key2=value2" (the original format), or null when there are none
    default String getSessionSettings() {
        Map<String, String> settings = sessionSettings();
        if (settings.isEmpty()) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        settings.forEach((key, value) -> text.append(text.length() == 0 ? "" : ";").append(key).append('=').append(value));
        return text.toString();
    }

    // Session settings applied on every new connection, e.g. app.tenant_id -> 1 for row-level security
    default Map<String, String> sessionSettings() {
        return Map.of();
    }

    // Engine of this target; by default derived from the JDBC URL
    default PostgresDialect dialect() {
        return PostgresDialect.forJdbcUrl(getUrl());
    }

    // Pool size limit for this target; 0 means the framework-wide limit
    default int poolMaxSize() {
        return 0;
    }

    // Label for logs and errors; never contains the password
    default String description() {
        return "DbTarget[" + getUrl() + ", user=" + getUsername() + "]";
    }

    // Target for a configured connection spec
    static DbTarget fromSpec(DbConnectionSpec spec) {
        PostgresDialect dialect = PostgresDialect.forType(spec.type());
        return new ResolvedDbTarget("DbTarget[" + spec.name() + ": " + spec.host() + "/" + spec.database() + "]",
                dialect, dialect.jdbcUrl(spec), spec.user(), spec.password(), spec.sessionSettings(), spec.poolMaxSize());
    }

    // Target from literal values, for a database that is not in configuration
    static DbTarget custom(String url, String username, String password) {
        return new ResolvedDbTarget("DbTarget[custom:" + url + "]", PostgresDialect.forJdbcUrl(url), url, username, password,
                Map.of(), 0);
    }

    /**
     * Target from literal values with session settings written as "key=value;key2=value2"
     */
    static DbTarget custom(String url, String username, String password, String sessionSettings) {
        return new ResolvedDbTarget("DbTarget[custom:" + url + "]", PostgresDialect.forJdbcUrl(url), url, username, password,
                parseSessionSettings(sessionSettings), 0);
    }

    // Parses "key=value;key2=value2"; blank text and pairs without '=' are ignored, like the original implementation
    static Map<String, String> parseSessionSettings(String text) {
        Map<String, String> settings = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return settings;
        }
        for (String pair : text.split(";")) {
            String trimmed = pair.trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0) {
                settings.put(trimmed.substring(0, eq).trim(), trimmed.substring(eq + 1).trim());
            }
        }
        return settings;
    }
}
