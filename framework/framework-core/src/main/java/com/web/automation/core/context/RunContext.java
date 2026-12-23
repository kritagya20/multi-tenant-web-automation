package com.web.automation.core.context;

import com.web.automation.core.config.Config;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Everything a test needs to know about the run it belongs to: identity (tenant, app, environment, mode),
 * the resolved {@link Config}, the framework parameters from the suite and the optional virtual user.
 * Immutable and safe to share between threads. One instance exists per TestNG {@code <test>} block.
 * Credentials are deliberately not part of it.
 */
public final class RunContext {

    private final RunIdentity identity;
    private final Config config;
    private final Map<String, String> parameters;
    private final String testName;
    private final String userId;

    RunContext(RunIdentity identity, Config config, Map<String, String> parameters, String testName, String userId) {
        this.identity = Objects.requireNonNull(identity, "identity");
        this.config = Objects.requireNonNull(config, "config");
        this.parameters = Map.copyOf(parameters);
        this.testName = Objects.requireNonNull(testName, "testName");
        this.userId = userId;
    }

    public RunIdentity identity() {
        return identity;
    }

    public Config config() {
        return config;
    }

    // Name of the TestNG <test> block this context belongs to
    public String testName() {
        return testName;
    }

    // The suite parameter, when it was supplied
    public Optional<String> parameter(String name) {
        return Optional.ofNullable(parameters.get(name));
    }

    // The suite parameter, or an error naming it
    public String requireParameter(String name) {
        return parameter(name).orElseThrow(() ->
                new IllegalStateException("Run parameter '" + name + "' is not set for " + identity.key() + " (mode " + identity.mode().lower() + ")."));
    }

    // True when the suite asked for debugger logging
    public boolean debugger() {
        return parameter(RunParameters.DEBUGGER).map(Boolean::parseBoolean).orElse(false);
    }

    // The virtual user this context belongs to, if any (used by load runs)
    public Optional<String> userId() {
        return Optional.ofNullable(userId);
    }

    // Same run, bound to one virtual user; configuration and parameters are shared
    public RunContext forUser(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("user id must not be blank");
        }
        return new RunContext(identity, config, parameters, testName, id);
    }

    // Unique label of this context for per-run storage keys: "acme/shop/stage#<test>" plus "@<user>" for a virtual user
    public String executionId() {
        return identity.key() + "#" + testName + (userId == null ? "" : "@" + userId);
    }

    @Override
    public String toString() {
        return "RunContext[" + executionId() + ", mode=" + identity.mode().lower() + "]";
    }
}
