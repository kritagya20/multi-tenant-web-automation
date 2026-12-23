package com.web.automation.core.context;

import com.web.automation.core.config.ConfigException;

import java.util.Locale;

/** What kind of run this is. Decides which parameters and configuration keys are mandatory. */
public enum RunMode {

    UI,
    API;

    // Parses "ui" or "api" (case-insensitive); anything else is a configuration error
    public static RunMode parse(String value) {
        if (value != null) {
            for (RunMode mode : values()) {
                if (mode.name().equalsIgnoreCase(value.trim())) {
                    return mode;
                }
            }
        }
        throw new ConfigException("Run parameter 'mode' must be one of ui, api but is '" + value + "'.");
    }

    // The lower-case form used in suite files and reports
    public String lower() {
        return name().toLowerCase(Locale.ROOT);
    }
}
