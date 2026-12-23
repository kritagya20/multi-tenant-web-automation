package com.web.automation.core.context;

/** Name of a tenant (company), for example {@code acme}. */
public record TenantId(String value) {

    public TenantId {
        value = Identifiers.normalise("tenant", value);
    }

    public static TenantId of(String value) {
        return new TenantId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
