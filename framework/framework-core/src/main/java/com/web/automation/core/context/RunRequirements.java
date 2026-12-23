package com.web.automation.core.context;

import java.util.List;

/** The configuration keys a run must have, by mode. Extended as the framework gains features (database, API services). */
public final class RunRequirements {

    private RunRequirements() {
    }

    // Keys that must exist and be non-empty before any test of this mode starts
    public static List<String> requiredConfigKeys(RunMode mode) {
        switch (mode) {
            case UI:
                return List.of("ui.baseUrl");
            case API:
                return List.of();
            default:
                throw new IllegalStateException("Unhandled run mode " + mode);
        }
    }
}
