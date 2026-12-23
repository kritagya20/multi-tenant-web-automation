package com.web.automation.core.context;

import com.web.automation.core.config.ConfigException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Reads and validates the parameters that describe a run, from a JVM system property ({@code -Dname=value})
 * or the suite XML ({@code <parameter name="..." value="..."/>}); the system property wins.
 *
 * <p>There are no defaults: {@code tenant}, {@code app}, {@code env}, {@code mode} and {@code debugger} are mandatory,
 * and in UI mode so are {@code browser} and {@code network}.
 * Every missing or invalid value is reported in one exception.</p>
 */
public final class RunParameters {

    public static final String TENANT = "tenant";
    public static final String APP = "app";
    public static final String ENV = "env";
    public static final String MODE = "mode";
    public static final String BROWSER = "browser";
    public static final String NETWORK = "network";
    public static final String DEBUGGER = "debugger";
    // The removed parameter; a suite that still sets it fails with a message saying what to use instead
    private static final String REMOVED_PLATFORM = "platform";

    private static final Set<String> NETWORKS = Set.of("normal", "slow3g", "fast3g", "4g", "offline");
    private static final Pattern BROWSER_FORMAT = Pattern.compile("(chrome|firefox|edge)(-(headless|normal))?");

    private final RunIdentity identity;
    private final Map<String, String> values;

    private RunParameters(RunIdentity identity, Map<String, String> values) {
        this.identity = identity;
        this.values = Map.copyOf(values);
    }

    public RunIdentity identity() {
        return identity;
    }

    // The validated framework parameters (no credentials), keyed by parameter name
    public Map<String, String> values() {
        return values;
    }

    // Resolves and validates the parameters; throws ConfigException listing every problem at once
    public static RunParameters resolve(Function<String, String> systemProperty, Map<String, String> suiteParameters) {
        Lookup lookup = new Lookup(systemProperty, suiteParameters);
        List<String> problems = new ArrayList<>();
        Map<String, String> values = new LinkedHashMap<>();

        String platform = lookup.get(REMOVED_PLATFORM);
        if (platform != null) {
            problems.add("parameter 'platform' (" + platform + ") no longer exists; set 'tenant' and 'app' instead"
                    + " (for example tenant=acme, app=shop).");
        }
        String tenant = lookup.require(TENANT, problems);
        String app = lookup.require(APP, problems);
        String env = lookup.require(ENV, problems);
        String modeText = lookup.require(MODE, problems);
        RunMode mode = null;
        if (modeText != null) {
            mode = guard(problems, () -> RunMode.parse(modeText));
        }
        boolean uiParametersRequired = mode == null || mode == RunMode.UI;
        String browser = uiParametersRequired ? lookup.require(BROWSER, problems) : lookup.get(BROWSER);
        String network = uiParametersRequired ? lookup.require(NETWORK, problems) : lookup.get(NETWORK);
        String debugger = lookup.require(DEBUGGER, problems);

        TenantId tenantId = tenant == null ? null : guard(problems, () -> TenantId.of(tenant));
        AppId appId = app == null ? null : guard(problems, () -> AppId.of(app));
        EnvId envId = env == null ? null : guard(problems, () -> EnvId.of(env));
        requireBoolean(problems, DEBUGGER, debugger);
        if (uiParametersRequired) {
            if (browser != null && !BROWSER_FORMAT.matcher(browser.toLowerCase(Locale.ROOT)).matches()) {
                problems.add("parameter 'browser' is '" + browser + "'; use chrome, firefox or edge, optionally with -headless or -normal.");
            }
            if (network != null && !NETWORKS.contains(network.toLowerCase(Locale.ROOT))) {
                problems.add("parameter 'network' is '" + network + "'; use one of " + NETWORKS + ".");
            }
        }
        if (!problems.isEmpty()) {
            throw new ConfigException("Invalid run parameters:\n  - " + String.join("\n  - ", problems)
                    + "\nSet each one in the suite XML as <parameter name=\"...\" value=\"...\"/> or on the command line as -D<name>=<value>."
                    + " There are no defaults.");
        }

        values.put(TENANT, tenantId.value());
        values.put(APP, appId.value());
        values.put(ENV, envId.value());
        values.put(MODE, mode.lower());
        values.put(DEBUGGER, debugger.toLowerCase(Locale.ROOT));
        if (uiParametersRequired) {
            values.put(BROWSER, browser.toLowerCase(Locale.ROOT));
            values.put(NETWORK, network.toLowerCase(Locale.ROOT));
        }
        return new RunParameters(new RunIdentity(tenantId, appId, envId, mode), values);
    }

    private static void requireBoolean(List<String> problems, String name, String value) {
        if (value != null && !value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            problems.add("parameter '" + name + "' is '" + value + "'; use true or false.");
        }
    }

    // Runs the conversion; a ConfigException becomes one more problem and the result is null
    private static <T> T guard(List<String> problems, Supplier<T> conversion) {
        try {
            return conversion.get();
        } catch (ConfigException e) {
            problems.add(e.getMessage());
            return null;
        }
    }

    /** One place that knows the precedence: system property, then suite parameter; blank counts as absent. */
    private static final class Lookup {

        private final Function<String, String> systemProperty;
        private final Map<String, String> suite;

        Lookup(Function<String, String> systemProperty, Map<String, String> suite) {
            this.systemProperty = systemProperty;
            this.suite = suite;
        }

        String get(String name) {
            String value = systemProperty.apply(name);
            if (value == null || value.isBlank()) {
                value = suite.get(name);
            }
            return value == null || value.isBlank() ? null : value.trim();
        }

        // The value, or null after recording a "missing" problem
        String require(String name, List<String> problems) {
            String value = get(name);
            if (value == null) {
                problems.add("missing parameter '" + name + "'.");
            }
            return value;
        }
    }
}
