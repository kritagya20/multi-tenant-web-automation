package com.web.automation.ui.network;

import java.util.EnumSet;

/**
 * Defines network resource categories for API telemetry logging.
 * Allows switching and multi-selecting log types (e.g. XHR, FETCH, CSS, SCRIPT).
 * Default log level restricts output to API calls only (XHR and FETCH).
 */
public enum NetworkLogType {
    XHR,
    FETCH,
    SCRIPT,
    CSS,
    IMAGE,
    FONT,
    BEACON,
    IFRAME,
    OTHER;

    // Convenience groups
    public static final EnumSet<NetworkLogType> API_ONLY = EnumSet.of(XHR, FETCH);
    public static final EnumSet<NetworkLogType> ALL = EnumSet.allOf(NetworkLogType.class);

    //Parses a comma-separated string or system property into a multi-selected EnumSet.
    public static EnumSet<NetworkLogType> parseConfig(String config) {
        if (config == null || config.isBlank() || "API".equalsIgnoreCase(config.trim())) {
            return EnumSet.copyOf(API_ONLY);
        }
        if ("ALL".equalsIgnoreCase(config.trim())) {
            return EnumSet.copyOf(ALL);
        }
        EnumSet<NetworkLogType> set = EnumSet.noneOf(NetworkLogType.class);
        for (String part : config.split(",")) {
            String trimmed = part.trim().toUpperCase();
            if ("API".equals(trimmed)) {
                set.addAll(API_ONLY);
            } else {
                try {
                    set.add(NetworkLogType.valueOf(trimmed));
                } catch (IllegalArgumentException ignored) {}
            }
        }
        return set.isEmpty() ? EnumSet.copyOf(API_ONLY) : set;
    }
}
