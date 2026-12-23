package com.web.automation.reporting.extent;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunParameters;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The report's suite-level badges (tenant, app, env, mode, browser, network, suite), collected from every {@code <test>}
 * block that ran. A suite with a UI and an API block shows {@code MODE: API, UI}; a value a block does not have (an API
 * block has no browser) never hides the value of another block. Thread-safe: parallel blocks record at the same time.
 * The key {@code platform} ("ACME-SHOP") is kept for readers of older run JSON.
 */
public final class EnvironmentMetadataResolver {

    static final String NOT_AVAILABLE = "NA";
    static final String DEFAULT_SUITE = "REGRESSION";
    static final String[] KEYS = {"tenant", "app", "platform", "env", "mode", "browser", "network", "suite"};

    private final Map<String, Set<String>> seen = new ConcurrentHashMap<>();

    // Adds the values of one run (null when none is bound yet) and returns the badges of everything recorded so far
    public Map<String, String> record(RunContext run, String tags) {
        if (run != null) {
            add("tenant", run.identity().tenant().value());
            add("app", run.identity().app().value());
            add("platform", run.identity().tenant() + "-" + run.identity().app());
            add("env", run.identity().env().value());
            add("mode", run.identity().mode().lower());
            add("browser", run.parameter(RunParameters.BROWSER).orElse(null));
            add("network", run.parameter(RunParameters.NETWORK).orElse(null));
        }
        add("suite", tags);
        return badges();
    }

    // Every badge: the distinct recorded values upper-cased, sorted and comma-separated, or NA (suite: REGRESSION)
    public Map<String, String> badges() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String key : KEYS) {
            Set<String> values = seen.get(key);
            String fallback = "suite".equals(key) ? DEFAULT_SUITE : NOT_AVAILABLE;
            if (values == null) {
                result.put(key, fallback);
                continue;
            }
            synchronized (values) {
                result.put(key, values.isEmpty() ? fallback : String.join(", ", values));
            }
        }
        return result;
    }

    private void add(String key, String value) {
        if (value != null && !value.isBlank()) {
            seen.computeIfAbsent(key, k -> Collections.synchronizedSet(new TreeSet<>())).add(value.trim().toUpperCase(Locale.ROOT));
        }
    }
}
