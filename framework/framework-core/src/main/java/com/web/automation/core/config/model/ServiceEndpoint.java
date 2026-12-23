package com.web.automation.core.config.model;

/** A named backend service (for example "auth" or "orders") and its base URL, without a trailing slash. */
public record ServiceEndpoint(String name, String baseUrl) {

    public ServiceEndpoint {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Service name must not be blank");
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Base URL of service '" + name + "' must not be blank");
        }
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
