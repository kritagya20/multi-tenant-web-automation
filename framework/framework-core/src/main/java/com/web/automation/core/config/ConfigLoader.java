package com.web.automation.core.config;

import com.web.automation.core.config.source.ClasspathYamlSource;
import com.web.automation.core.config.source.ConfigSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the {@link Config} of one run by merging YAML layers, lowest precedence first:
 * <ol>
 *   <li>{@code config/framework.yml} (framework-wide tuning)</li>
 *   <li>{@code config/<tenant>/tenant.yml}</li>
 *   <li>{@code config/<tenant>/<app>/app.yml}</li>
 *   <li>{@code config/<tenant>/<app>/env/<env>.yml}</li>
 * </ol>
 * Command-line and environment overrides sit above all of them (see {@link RuntimeOverrides}).
 * Every required layer must exist; all missing layers are reported together.
 */
public final class ConfigLoader {

    private ConfigLoader() {
    }

    // Loads the four standard layers for the location from the classpath
    public static Config load(ConfigLocation location, ConfigEnvironment environment) {
        return load(location, environment, standardSources(location, environment.classLoader()));
    }

    // Loads the given layers (lowest precedence first); used directly by tests
    public static Config load(ConfigLocation location, ConfigEnvironment environment, List<ConfigSource> sources) {
        Map<String, Config.Entry> merged = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        for (ConfigSource source : sources) {
            Optional<Map<String, String>> layer = source.read();
            if (layer.isEmpty()) {
                if (source.required()) {
                    missing.add(source.name());
                }
                continue;
            }
            for (Map.Entry<String, String> e : layer.get().entrySet()) {
                merged.put(e.getKey(), new Config.Entry(e.getValue(), source.name()));
            }
        }
        if (!missing.isEmpty()) {
            throw new ConfigException("No configuration found for " + location.description() + ". Missing: " + String.join(", ", missing)
                    + ". Check the tenant/app/env values and that the tenant and app modules are on the classpath.");
        }
        ConfigOverrides overrides = new RuntimeOverrides(environment.systemProperties(), environment.environment(),
                location.environmentVariablePrefix());
        return Config.layered(location.description(), merged, overrides, environment.placeholderResolver());
    }

    // The framework, tenant, app and environment layers, all required
    public static List<ConfigSource> standardSources(ConfigLocation location, ClassLoader classLoader) {
        return List.of(
                new ClasspathYamlSource(location.frameworkResource(), true, classLoader),
                new ClasspathYamlSource(location.tenantResource(), true, classLoader),
                new ClasspathYamlSource(location.appResource(), true, classLoader),
                new ClasspathYamlSource(location.envResource(), true, classLoader));
    }
}
