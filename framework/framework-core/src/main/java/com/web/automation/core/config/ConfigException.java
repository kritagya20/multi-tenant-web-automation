package com.web.automation.core.config;

/**
 * Raised for every configuration problem: a missing key, an unresolved placeholder, a malformed value
 * or a missing run parameter. The message always names the key and says where to fix it.
 */
public class ConfigException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConfigException(String message) {
        super(message);
    }

    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
