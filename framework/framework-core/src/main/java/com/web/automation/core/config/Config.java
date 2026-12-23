package com.web.automation.core.config;

import com.web.automation.core.config.model.DbConnectionSpec;
import com.web.automation.core.config.model.ServiceEndpoint;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Read-only configuration of one run (one tenant, app and environment), built by {@link ConfigLoader}.
 *
 * <p>Keys are dotted paths such as {@code ui.baseUrl} or {@code databases.main.host}. Resolution order for a key:
 * system property / environment override, then the YAML layers (environment file, app file, tenant file, framework file).
 * Placeholders are expanded when a key is read, so a secret that a run never needs does not have to exist.
 * Instances are immutable and safe to share between threads.</p>
 */
public final class Config {

    private static final String DATABASES = "databases.";

    /** One raw value and the layer it came from. */
    public record Entry(String raw, String source) {
    }

    private final String description;
    private final Map<String, Entry> entries;
    private final ConfigOverrides overrides;
    private final PlaceholderResolver resolver;

    private Config(String description, Map<String, Entry> entries, ConfigOverrides overrides, PlaceholderResolver resolver) {
        this.description = description;
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
        this.overrides = overrides;
        this.resolver = resolver;
    }

    // Config built from the YAML layers of one run
    static Config layered(String description, Map<String, Entry> entries, ConfigOverrides overrides,
                          PlaceholderResolver resolver) {
        return new Config(description, entries, overrides, resolver);
    }

    // What this configuration is for, for example "acme/shop/stage"
    public String description() {
        return description;
    }

    // True when a value exists for the path, even an empty one
    public boolean has(String path) {
        requirePath(path);
        return overrides.find(path).isPresent() || entries.containsKey(path);
    }

    // The value with placeholders expanded; empty only when the key does not exist. An empty string is a real value.
    public Optional<String> get(String path) {
        requirePath(path);
        Optional<String> override = overrides.find(path);
        String raw = override.isPresent() ? override.get() : rawOrNull(path);
        return raw == null ? Optional.empty() : Optional.of(resolver.resolve(path, raw));
    }

    // Like get, but treats an empty value as absent
    public Optional<String> getNonBlank(String path) {
        return get(path).filter(value -> !value.isBlank());
    }

    // The value of a key that must exist and be non-empty
    public String require(String path) {
        Optional<String> value = get(path);
        if (value.isEmpty()) {
            throw new ConfigException("Missing config key '" + path + "' for " + description
                    + ". Add it to the environment, app or tenant YAML, or pass -D" + RuntimeOverrides.SYSTEM_PROPERTY_PREFIX + path + "=<value>.");
        }
        if (value.get().isBlank()) {
            throw new ConfigException("Config key '" + path + "' for " + description + " is empty (defined in "
                    + source(path).orElse("an override") + ").");
        }
        return value.get();
    }

    // The value of a key that must be a whole number
    public int requireInt(String path) {
        String text = require(path);
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new ConfigException("Config key '" + path + "' for " + description + " must be a whole number but is '"
                    + SecretMasker.mask(path, text) + "' (defined in " + source(path).orElse("an override") + ").", e);
        }
    }

    // The layer that supplied the key (an override wins over files)
    public Optional<String> source(String path) {
        requirePath(path);
        if (overrides.find(path).isPresent()) {
            return Optional.of("override");
        }
        Entry entry = entries.get(path);
        return entry == null ? Optional.empty() : Optional.of(entry.source());
    }

    // Every key defined in a YAML layer that starts with the prefix, in sorted order (overrides of unknown keys are not listed)
    public Set<String> keysWithPrefix(String prefix) {
        Set<String> keys = new TreeSet<>();
        for (String key : entries.keySet()) {
            if (key.startsWith(prefix)) {
                keys.add(key);
            }
        }
        return keys;
    }

    // True when the value must never be logged: the key names a credential or the value comes from ${secret:...}
    public boolean isSensitive(String path) {
        if (SecretMasker.isSensitiveKey(path)) {
            return true;
        }
        Entry entry = entries.get(path);
        return entry != null && PlaceholderResolver.containsSecretPlaceholder(entry.raw());
    }

    // Every YAML key with secrets masked and placeholders left unexpanded; safe to log
    public Map<String, String> maskedSnapshot() {
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (Map.Entry<String, Entry> e : entries.entrySet()) {
            snapshot.put(e.getKey(), isSensitive(e.getKey()) ? LogMasking.mask(e.getValue().raw()) : e.getValue().raw());
        }
        return snapshot;
    }

    // The service with the given name from api.services.<name>.baseUrl
    public ServiceEndpoint service(String name) {
        return new ServiceEndpoint(name, require("api.services." + name + ".baseUrl"));
    }

    // Name of the connection used when none is named: databases.default
    public String defaultDatabaseName() {
        return require("databases.default");
    }

    // Names of every configured connection (the "default" and "enabled" switches are not connections)
    public Set<String> databaseNames() {
        Set<String> names = new LinkedHashSet<>();
        for (String key : keysWithPrefix(DATABASES)) {
            String name = key.substring(DATABASES.length()).split("\\.", 2)[0];
            if (!"default".equals(name) && !"enabled".equals(name)) {
                names.add(name);
            }
        }
        return names;
    }

    // The named database connection from databases.<name>.*
    public DbConnectionSpec database(String name) {
        if (!databaseNames().contains(name)) {
            throw new ConfigException("No database named '" + name + "' is configured for " + description
                    + ". Configured: " + databaseNames() + ".");
        }
        String base = DATABASES + name + ".";
        String settingsPrefix = base + "sessionSettings.";
        Map<String, String> settings = new LinkedHashMap<>();
        for (String key : keysWithPrefix(settingsPrefix)) {
            settings.put(key.substring(settingsPrefix.length()), get(key).orElse(""));
        }
        int poolMaxSize = get(base + "pool.maxSize").filter(text -> !text.isBlank()).isPresent() ? requireInt(base + "pool.maxSize") : 0;
        return new DbConnectionSpec(name, require(base + "type"), require(base + "host"), requireInt(base + "port"),
                require(base + "name"), require(base + "user"), require(base + "password"), settings, poolMaxSize);
    }

    @Override
    public String toString() {
        return "Config[" + description + ", " + entries.size() + " keys]";
    }

    private String rawOrNull(String path) {
        Entry entry = entries.get(path);
        return entry == null ? null : entry.raw();
    }

    private static void requirePath(String path) {
        Objects.requireNonNull(path, "config path");
        if (path.isBlank()) {
            throw new IllegalArgumentException("config path must not be blank");
        }
    }
}
