package com.web.automation.api.endpoint;

import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.service.ServiceRef;

import java.util.List;
import java.util.Set;

/**
 * One endpoint of a backend: its service, path template and the facts tests and security checks rely on.
 * Implemented by one enum per feature, e.g. {@code OrderEndpoints implements EndpointContract}.
 * The path is relative to the service base URL and may contain {@code {name}} placeholders.
 */
public interface EndpointContract {

    // The service whose base URL this path is relative to
    ServiceRef service();

    // Path template, e.g. "/api/v1/orders/{id}"
    String path();

    // Methods the endpoint accepts
    Set<HttpMethod> allowedMethods();

    // True when a request without credentials must be rejected
    boolean authenticationRequired();

    RateLimitProfile rateLimitProfile();

    // True when calling the method changes server data. Defaults to the method's nature; override for a read sent as POST
    // (e.g. a lookup with a body), so load tools and reports do not count it as a write.
    default boolean changesState(HttpMethod method) {
        return method.changesState();
    }

    // True when at least one allowed method changes server data; security checks send write methods only when asked
    default boolean writes() {
        return allowedMethods().stream().anyMatch(this::changesState);
    }

    // Statuses a successful call of this method returns (for load tools and contract checks); empty when not declared
    default Set<Integer> expectedStatuses(HttpMethod method) {
        return Set.of();
    }

    // The placeholder names of the path, in order
    default List<String> pathParameters() {
        return PathTemplate.placeholders(path());
    }
}
