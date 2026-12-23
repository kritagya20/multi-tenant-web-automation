package com.web.automation.api.client;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;

/**
 * Tuning values of the REST client, read from the run configuration ({@code framework.api.*} and
 * {@code framework.slowApiThresholdMs}; framework.yml holds the values every run starts from).
 */
public record ApiSettings(int connectTimeoutMs, int readTimeoutMs, boolean responseLeakCheck, int slowThresholdMs) {

    public static final String CONNECT_TIMEOUT = "framework.api.connectTimeoutMs";
    public static final String READ_TIMEOUT = "framework.api.readTimeoutMs";
    public static final String RESPONSE_LEAK_CHECK = "framework.api.responseLeakCheck";
    public static final String SLOW_THRESHOLD = "framework.slowApiThresholdMs";

    public ApiSettings {
        requirePositive(CONNECT_TIMEOUT, connectTimeoutMs);
        requirePositive(READ_TIMEOUT, readTimeoutMs);
        requirePositive(SLOW_THRESHOLD, slowThresholdMs);
    }

    public static ApiSettings from(Config config) {
        return new ApiSettings(config.requireInt(CONNECT_TIMEOUT), config.requireInt(READ_TIMEOUT),
                requireBoolean(config, RESPONSE_LEAK_CHECK), config.requireInt(SLOW_THRESHOLD));
    }

    private static boolean requireBoolean(Config config, String key) {
        String value = config.require(key).trim();
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw new ConfigException("Config key '" + key + "' for " + config.description() + " must be true or false but is '" + value + "'.");
    }

    private static void requirePositive(String key, int value) {
        if (value <= 0) {
            throw new ConfigException("Config key '" + key + "' must be greater than 0 but is " + value + ".");
        }
    }
}
