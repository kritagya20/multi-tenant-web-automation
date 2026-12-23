package com.web.automation.core.context;

/** Name of an environment, for example {@code dev}, {@code stage} or {@code uat}. The set of valid names is defined by the config files, not here. */
public record EnvId(String value) {

    public EnvId {
        value = Identifiers.normalise("env", value);
    }

    public static EnvId of(String value) {
        return new EnvId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
