package com.web.automation.database;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.config.model.DbConnectionSpec;
import com.web.automation.database.connection.DbTarget;
import com.web.automation.database.query.QueryPolicy;

import java.util.ArrayList;
import java.util.List;

/**
 * Start-up check of the {@code databases} section, run before any test. Opens no connection; it proves that every
 * value a connection needs is present, typed and resolvable (including the password secret) and that the engine is supported.
 */
public final class DatabaseConfigCheck {

    private DatabaseConfigCheck() {
    }

    // Problems as readable messages; empty when the section is usable or absent
    public static List<String> problems(Config config) {
        List<String> problems = new ArrayList<>();
        try {
            QueryPolicy.fromConfig(config);
        } catch (RuntimeException e) {
            problems.add("framework.database settings: " + e.getMessage());
        }
        if (config.databaseNames().isEmpty()) {
            return problems;
        }
        String enabled = config.get("databases.enabled").map(String::trim).orElse(null);
        if (enabled == null || !(enabled.equalsIgnoreCase("true") || enabled.equalsIgnoreCase("false"))) {
            problems.add("databases.enabled must be true or false (it is " + (enabled == null ? "missing" : "'" + enabled + "'") + ").");
            return problems;
        }
        if (!Boolean.parseBoolean(enabled)) {
            return problems;
        }
        String defaultName;
        try {
            defaultName = config.defaultDatabaseName();
        } catch (ConfigException e) {
            problems.add(e.getMessage());
            return problems;
        }
        if (!config.databaseNames().contains(defaultName)) {
            return problems; // reported by ConfigValidator ("databases.default is ... but the configured databases are ...")
        }
        try {
            DbConnectionSpec spec = config.database(defaultName);
            DbTarget.fromSpec(spec);
        } catch (RuntimeException e) {
            problems.add("database '" + defaultName + "': " + e.getMessage());
        }
        return problems;
    }
}
