package com.web.automation.core.context;

import com.web.automation.core.config.ConfigException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared validation for tenant, app and environment names. They appear in resource paths, environment
 * variable names and report folders, so they are restricted to a small safe alphabet and normalised to lower case.
 */
final class Identifiers {

    private static final Pattern VALID = Pattern.compile("[a-z][a-z0-9-]{0,31}");

    private Identifiers() {
    }

    // Trims, lower-cases and validates; kind is only used in the error message
    static String normalise(String kind, String value) {
        if (value == null || value.isBlank()) {
            throw new ConfigException("Run parameter '" + kind + "' must not be empty.");
        }
        String normalised = value.trim().toLowerCase(Locale.ROOT);
        if (!VALID.matcher(normalised).matches()) {
            throw new ConfigException("Run parameter '" + kind + "' has the invalid value '" + value
                    + "'. Use 1 to 32 characters: a lower-case letter first, then letters, digits or '-'.");
        }
        return normalised;
    }
}
