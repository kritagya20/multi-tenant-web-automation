package com.web.automation.core.context;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.config.ConfigLoader;
import com.web.automation.core.config.ConfigLocation;
import com.web.automation.core.config.ConfigValidator;
import com.web.automation.database.DatabaseConfigCheck;

import java.util.List;

/** Builds the {@link RunContext} of a {@code <test>} block from its validated parameters. Pure: no TestNG types. */
public final class RunContextFactory {

    private RunContextFactory() {
    }

    /**
     * Every run must have a complete, valid YAML configuration (its folders define which tenants and apps exist);
     * any problem fails here, before a browser or connection is opened.
     */
    public static RunContext create(String testName, RunParameters parameters, ConfigEnvironment environment) {
        RunIdentity identity = parameters.identity();
        ConfigLocation location = new ConfigLocation(identity.tenant().value(), identity.app().value(),
                identity.env().value(), identity.envVarPrefix());
        Config config = ConfigLoader.load(location, environment);
        ConfigValidator.validate(config, RunRequirements.requiredConfigKeys(identity.mode()), List.of(DatabaseConfigCheck::problems));
        return new RunContext(identity, config, parameters.values(), testName, null);
    }
}
