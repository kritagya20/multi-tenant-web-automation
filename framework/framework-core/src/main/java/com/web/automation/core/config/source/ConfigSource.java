package com.web.automation.core.config.source;

import java.util.Map;
import java.util.Optional;

/**
 * One configuration layer. A source returns flat dotted keys (for example {@code databases.main.host})
 * mapped to raw text; placeholders are still unexpanded at this level.
 */
public interface ConfigSource {

    // Human-readable origin used in error messages and key provenance, e.g. "classpath:config/acme/tenant.yml"
    String name();

    // When true, a missing layer is a configuration error; when false it is silently skipped
    boolean required();

    // The layer's keys, or empty when the layer does not exist
    Optional<Map<String, String>> read();
}
