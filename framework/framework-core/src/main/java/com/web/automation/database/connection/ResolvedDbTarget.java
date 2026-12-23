package com.web.automation.database.connection;

import com.web.automation.database.dialect.PostgresDialect;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** The standard {@link DbTarget}: immutable values; {@code toString} is the description and never contains the password. */
final class ResolvedDbTarget implements DbTarget {

    private final String description;
    private final PostgresDialect dialect;
    private final String url;
    private final String username;
    private final String password;
    private final Map<String, String> sessionSettings;
    private final int poolMaxSize;

    ResolvedDbTarget(String description, PostgresDialect dialect, String url, String username, String password,
                     Map<String, String> sessionSettings, int poolMaxSize) {
        this.description = description;
        this.dialect = Objects.requireNonNull(dialect, "dialect");
        this.url = requireText(url, "url");
        this.username = requireText(username, "username");
        this.password = password;
        this.sessionSettings = Collections.unmodifiableMap(new LinkedHashMap<>(sessionSettings));
        this.poolMaxSize = poolMaxSize;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Database " + name + " must not be blank");
        }
        return value;
    }

    @Override
    public String getUrl() {
        return url;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Map<String, String> sessionSettings() {
        return sessionSettings;
    }

    @Override
    public PostgresDialect dialect() {
        return dialect;
    }

    @Override
    public int poolMaxSize() {
        return poolMaxSize;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public String toString() {
        return description;
    }
}
