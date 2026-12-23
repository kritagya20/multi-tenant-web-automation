package com.web.automation.api.service;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.model.ServiceEndpoint;

/**
 * A backend service an app talks to, named as in configuration ({@code api.services.<name>.baseUrl}). Each app module
 * declares its services as an enum implementing this interface, so a base URL is never written in code and can differ
 * per tenant, app and environment.
 */
public interface ServiceRef {

    // The service name used in configuration, e.g. "auth" or "orders"
    String serviceName();

    // The base URL of this service in the given run configuration; fails naming the missing key
    default ServiceEndpoint resolve(Config config) {
        return config.service(serviceName());
    }

    // A service reference for a name, for code that reads the name from data rather than from an enum
    static ServiceRef named(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Service name must not be blank");
        }
        return () -> name;
    }
}
