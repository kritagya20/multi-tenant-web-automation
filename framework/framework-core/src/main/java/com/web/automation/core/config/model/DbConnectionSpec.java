package com.web.automation.core.config.model;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * A named database connection read from configuration. Immutable; {@code toString} never shows the password.
 *
 * @param name            the connection's name in configuration, for example "main"
 * @param type            engine key, for example "postgres"
 * @param database        database (schema) name on the server
 * @param sessionSettings settings applied right after connecting, for example {@code app.tenant_id -> 1}
 * @param poolMaxSize     upper bound of pooled connections for this database; 0 means "use framework.database.pool.maxSize"
 */
public record DbConnectionSpec(String name, String type, String host, int port, String database,
                               String user, String password, Map<String, String> sessionSettings, int poolMaxSize) {

    public DbConnectionSpec {
        sessionSettings = Map.copyOf(sessionSettings);
        if (poolMaxSize < 0) {
            throw new IllegalArgumentException("poolMaxSize of database '" + name + "' must not be negative");
        }
    }

    // Session settings as "key=value;key2=value2", or null when there are none (the legacy DbTarget format)
    public String sessionSettingsAsText() {
        if (sessionSettings.isEmpty()) {
            return null;
        }
        return sessionSettings.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(";"));
    }

    @Override
    public String toString() {
        return "DbConnectionSpec[" + name + ": " + type + "://" + host + ":" + port + "/" + database + ", user=" + user + "]";
    }
}
