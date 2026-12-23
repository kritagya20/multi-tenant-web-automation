package com.web.automation.core.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Startup check of a run's configuration. Verifies that every required key exists and resolves, that URLs
 * and ports are well formed and that the default database refers to a configured one.
 * All problems are collected and reported in a single exception, so one run shows everything that is wrong.
 */
public final class ConfigValidator {

    private ConfigValidator() {
    }

    // Throws one ConfigException listing every problem; returns normally when the configuration is usable
    public static void validate(Config config, Collection<String> requiredKeys) {
        validate(config, requiredKeys, List.of());
    }

    /**
     * Same, plus checks owned by other layers (for example the database layer), so a run still gets one combined report.
     * Each extra check returns its problems as messages; an exception it throws is reported as a problem too.
     */
    public static void validate(Config config, Collection<String> requiredKeys, List<Function<Config, List<String>>> extraChecks) {
        List<String> problems = new ArrayList<>();
        for (Function<Config, List<String>> extra : extraChecks) {
            try {
                problems.addAll(extra.apply(config));
            } catch (RuntimeException e) {
                problems.add(e.getMessage());
            }
        }
        for (String key : requiredKeys) {
            check(problems, () -> config.require(key));
        }
        for (String key : config.keysWithPrefix("")) {
            String lower = key.toLowerCase(Locale.ROOT);
            if (lower.endsWith("baseurl")) {
                checkUrl(problems, config, key);
            } else if (lower.startsWith("databases.") && lower.endsWith(".port")) {
                check(problems, () -> config.requireInt(key));
            }
        }
        check(problems, () -> config.get("databases.default").filter(name -> !name.isBlank()).ifPresent(name -> {
            if (!config.databaseNames().contains(name)) {
                problems.add("databases.default is '" + name + "' but the configured databases are " + config.databaseNames() + ".");
            }
        }));
        if (!problems.isEmpty()) {
            throw new ConfigException("Invalid configuration for " + config.description() + ":\n  - " + String.join("\n  - ", problems));
        }
    }

    // An empty URL means "not configured" and is skipped; anything else must be an absolute http(s) URL
    private static void checkUrl(List<String> problems, Config config, String key) {
        check(problems, () -> {
            String value = config.getNonBlank(key).orElse(null);
            if (value == null) {
                return;
            }
            try {
                URI uri = new URI(value);
                String scheme = uri.getScheme();
                if (uri.getHost() == null || scheme == null || !(scheme.equals("http") || scheme.equals("https"))) {
                    problems.add("Config key '" + key + "' must be an http(s) URL with a host but is '" + SecretMasker.mask(key, value) + "'.");
                }
            } catch (URISyntaxException e) {
                problems.add("Config key '" + key + "' is not a valid URL: " + e.getReason() + ".");
            }
        });
    }

    // Runs the lookup and records a ConfigException message instead of failing fast
    private static void check(List<String> problems, Runnable lookup) {
        try {
            lookup.run();
        } catch (ConfigException e) {
            problems.add(e.getMessage());
        }
    }
}
