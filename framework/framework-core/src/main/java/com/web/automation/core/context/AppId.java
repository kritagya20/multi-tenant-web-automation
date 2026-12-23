package com.web.automation.core.context;

/** Name of an application inside a tenant, for example {@code shop} or {@code admin}. */
public record AppId(String value) {

    public AppId {
        value = Identifiers.normalise("app", value);
    }

    public static AppId of(String value) {
        return new AppId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
