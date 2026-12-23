package com.web.automation.core.export;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.config.model.DbConnectionSpec;
import com.web.automation.core.context.RunIdentity;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The resolved configuration of one run as plain maps and lists, for tools outside the JVM (k6). Every key of every
 * YAML layer is resolved with overrides and secrets applied, so a reader needs no layering or placeholder logic of its
 * own. Pure: builds the document, writes nothing.
 *
 * <p>The document holds resolved secrets. {@code sensitiveKeys} lists the keys a reader must never log.</p>
 */
public final class ConfigExport {

    public static final int SCHEMA_VERSION = 1;
    private static final String SERVICES = "api.services.";
    private static final String BASE_URL = ".baseUrl";

    private ConfigExport() {
    }

    /**
     * Builds the export; fails with one message naming every key whose value cannot be resolved (for example a secret
     * that is set neither as an environment variable nor in .taf-secrets.yml).
     */
    public static Map<String, Object> of(Config config, RunIdentity run, Instant generatedAt) {
        Map<String, String> values = new TreeMap<>();
        List<String> unresolved = new ArrayList<>();
        boolean databasesEnabled = Boolean.parseBoolean(config.get("databases.enabled").orElse("false").trim());
        for (String key : config.keysWithPrefix("")) {
            // connections of a run with databases off are not used, so their secrets are neither needed nor exported
            if (!databasesEnabled && isConnectionKey(key)) {
                continue;
            }
            try {
                values.put(key, config.get(key).orElse(""));
            } catch (ConfigException e) {
                unresolved.add(key + ": " + e.getMessage());
            }
        }
        if (!unresolved.isEmpty()) {
            throw new ConfigException("Cannot export the configuration of " + run.key() + ": " + unresolved.size()
                    + " value(s) cannot be resolved:\n - " + String.join("\n - ", unresolved));
        }

        Map<String, Object> document = new LinkedHashMap<>();
        document.put("schemaVersion", SCHEMA_VERSION);
        document.put("kind", "resolved-config");
        document.put("warning", "Contains resolved secrets. Delete it after the run; never commit, upload or attach it.");
        document.put("generatedAt", generatedAt.toString());
        document.put("run", runSection(run));
        document.put("services", services(values));
        config.get("ui.baseUrl").ifPresent(url -> document.put("ui", Map.of("baseUrl", url)));
        document.put("databases", databases(config, values));
        document.put("allowedHosts", allowedHosts(values));
        document.put("sensitiveKeys", sensitiveKeys(config, values.keySet()));
        document.put("values", values);
        return document;
    }

    private static boolean isConnectionKey(String key) {
        return key.startsWith("databases.") && !key.equals("databases.enabled") && !key.equals("databases.default");
    }

    private static Map<String, Object> runSection(RunIdentity run) {
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("tenant", run.tenant().value());
        section.put("app", run.app().value());
        section.put("env", run.env().value());
        section.put("mode", run.mode().lower());
        section.put("key", run.key());
        section.put("envVarPrefix", run.envVarPrefix());
        return section;
    }

    // api.services.<name>.baseUrl -> { name: { baseUrl } }, base URLs without a trailing slash
    static Map<String, Object> services(Map<String, String> values) {
        Map<String, Object> services = new TreeMap<>();
        values.forEach((key, value) -> {
            if (key.startsWith(SERVICES) && key.endsWith(BASE_URL)) {
                String name = key.substring(SERVICES.length(), key.length() - BASE_URL.length());
                if (!name.contains(".")) {
                    services.put(name, Map.of("baseUrl", value.endsWith("/") ? value.substring(0, value.length() - 1) : value));
                }
            }
        });
        return services;
    }

    private static Map<String, Object> databases(Config config, Map<String, String> values) {
        Map<String, Object> section = new LinkedHashMap<>();
        boolean enabled = Boolean.parseBoolean(values.getOrDefault("databases.enabled", "false").trim());
        section.put("enabled", enabled);
        section.put("default", values.get("databases.default"));
        Map<String, Object> connections = new TreeMap<>();
        if (enabled) {
            for (String name : config.databaseNames()) {
                DbConnectionSpec spec = config.database(name);
                Map<String, Object> connection = new LinkedHashMap<>();
                connection.put("type", spec.type());
                connection.put("host", spec.host());
                connection.put("port", spec.port());
                connection.put("name", spec.database());
                connection.put("user", spec.user());
                connection.put("password", spec.password());
                connection.put("sessionSettings", new TreeMap<>(spec.sessionSettings()));
                connection.put("readOnly", true);
                connections.put(name, connection);
            }
        }
        section.put("connections", connections);
        return section;
    }

    // Host of every value that is an http(s) URL: the hosts this run talks to (service, UI, device-token and other URLs)
    static List<String> allowedHosts(Map<String, String> values) {
        Set<String> hosts = new TreeSet<>();
        for (String value : values.values()) {
            String text = value.trim();
            if (text.startsWith("http://") || text.startsWith("https://")) {
                try {
                    String host = URI.create(text).getHost();
                    if (host != null) {
                        hosts.add(host);
                    }
                } catch (IllegalArgumentException ignored) {
                    // not a URL after all (ConfigValidator reports malformed URL keys at run start)
                }
            }
        }
        return List.copyOf(hosts);
    }

    private static List<String> sensitiveKeys(Config config, Set<String> keys) {
        List<String> sensitive = new ArrayList<>();
        for (String key : keys) {
            if (config.isSensitive(key)) {
                sensitive.add(key);
            }
        }
        return sensitive;
    }
}
