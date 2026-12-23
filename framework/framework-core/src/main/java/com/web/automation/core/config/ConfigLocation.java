package com.web.automation.core.config;

/**
 * Where a run's configuration lives: tenant, app and environment folder names plus the environment-variable
 * prefix of its overrides. Kept separate from the run identity so the config package does not depend on the context package.
 */
public record ConfigLocation(String tenant, String app, String env, String environmentVariablePrefix) {

    // Label used in messages, e.g. "acme/shop/stage"
    public String description() {
        return tenant + "/" + app + "/" + env;
    }

    // Resource path of the framework-wide layer
    public String frameworkResource() {
        return "config/framework.yml";
    }

    // Resource path of the tenant layer
    public String tenantResource() {
        return "config/" + tenant + "/tenant.yml";
    }

    // Resource path of the app layer (all environments)
    public String appResource() {
        return "config/" + tenant + "/" + app + "/app.yml";
    }

    // Resource path of the environment layer
    public String envResource() {
        return "config/" + tenant + "/" + app + "/env/" + env + ".yml";
    }
}
