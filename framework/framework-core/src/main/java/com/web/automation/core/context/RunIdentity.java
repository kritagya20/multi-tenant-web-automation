package com.web.automation.core.context;

import java.util.Locale;
import java.util.Objects;

/** Which system a run targets and how: tenant, app, environment and mode. Immutable. */
public record RunIdentity(TenantId tenant, AppId app, EnvId env, RunMode mode) {

    public RunIdentity {
        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(app, "app");
        Objects.requireNonNull(env, "env");
        Objects.requireNonNull(mode, "mode");
    }

    // The short label used in logs, reports and error messages, e.g. "acme/shop/stage"
    public String key() {
        return tenant + "/" + app + "/" + env;
    }

    // Prefix of the environment variables that override this run's config, e.g. "TAF_ACME_SHOP_STAGE_"
    public String envVarPrefix() {
        return "TAF_" + upper(tenant.value()) + "_" + upper(app.value()) + "_" + upper(env.value()) + "_";
    }

    private static String upper(String value) {
        return value.toUpperCase(Locale.ROOT).replace('-', '_');
    }
}
