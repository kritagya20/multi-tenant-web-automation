package com.web.automation.core.config;

import java.util.Optional;

/** Highest-precedence values (command line and environment) that win over every file layer. */
public interface ConfigOverrides {

    // The override for a dotted key path, or empty when none is set
    Optional<String> find(String path);

    // No overrides at all
    static ConfigOverrides none() {
        return path -> Optional.empty();
    }
}
