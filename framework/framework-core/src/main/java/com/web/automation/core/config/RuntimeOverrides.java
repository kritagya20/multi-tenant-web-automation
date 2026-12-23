package com.web.automation.core.config;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Overrides read from the JVM and the process environment.
 * <ul>
 *   <li>System property {@code taf.<path>}, for example {@code -Dtaf.ui.baseUrl=https://...}</li>
 *   <li>Environment variable {@code TAF_<TENANT>_<APP>_<ENV>_<PATH>}, with the path upper-cased and every
 *       character other than a letter or digit replaced by an underscore</li>
 * </ul>
 * The system property wins over the environment variable.
 */
public final class RuntimeOverrides implements ConfigOverrides {

    public static final String SYSTEM_PROPERTY_PREFIX = "taf.";

    private final Function<String, String> systemProperties;
    private final Function<String, String> environment;
    private final String environmentPrefix;

    /**
     * @param environmentPrefix for example {@code TAF_ACME_SHOP_STAGE_}, see {@code RunIdentity#envVarPrefix()}
     */
    public RuntimeOverrides(Function<String, String> systemProperties, Function<String, String> environment,
                            String environmentPrefix) {
        this.systemProperties = systemProperties;
        this.environment = environment;
        this.environmentPrefix = environmentPrefix;
    }

    @Override
    public Optional<String> find(String path) {
        String fromProperty = systemProperties.apply(SYSTEM_PROPERTY_PREFIX + path);
        if (fromProperty != null) {
            return Optional.of(fromProperty);
        }
        return Optional.ofNullable(environment.apply(environmentVariableName(path)));
    }

    // The environment variable that overrides the given path in this run
    public String environmentVariableName(String path) {
        return environmentPrefix + path.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "_");
    }
}
