package com.web.automation.api.request;

import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.endpoint.PathTemplate;
import com.web.automation.api.http.HttpMethod;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * One HTTP call to an endpoint, described completely before it is sent: method, path and query parameters, extra
 * headers, body and whether credentials are attached. Immutable and safe to share between threads.
 *
 * <p>Header precedence when sent: framework headers, then the auth provider's headers, then {@link Builder#header}.
 * {@link Builder#withoutHeader} removes a header from the final set, for tests of a missing header.</p>
 */
public final class ApiRequest {

    private final EndpointContract endpoint;
    private final HttpMethod method;
    private final Map<String, Object> pathParams;
    private final Map<String, Object> queryParams;
    private final Map<String, String> headers;
    private final Set<String> removedHeaders;
    private final Object body;
    private final boolean authenticated;

    private ApiRequest(Builder builder) {
        this.endpoint = builder.endpoint;
        this.method = builder.method;
        this.pathParams = Collections.unmodifiableMap(new LinkedHashMap<>(builder.pathParams));
        this.queryParams = Collections.unmodifiableMap(new LinkedHashMap<>(builder.queryParams));
        this.headers = Collections.unmodifiableMap(new LinkedHashMap<>(builder.headers));
        this.removedHeaders = Collections.unmodifiableSet(new LinkedHashSet<>(builder.removedHeaders));
        this.body = builder.body;
        this.authenticated = builder.authenticated;
    }

    public static Builder get(EndpointContract endpoint) {
        return new Builder(endpoint, HttpMethod.GET);
    }

    public static Builder post(EndpointContract endpoint) {
        return new Builder(endpoint, HttpMethod.POST);
    }

    public static Builder put(EndpointContract endpoint) {
        return new Builder(endpoint, HttpMethod.PUT);
    }

    public static Builder patch(EndpointContract endpoint) {
        return new Builder(endpoint, HttpMethod.PATCH);
    }

    public static Builder delete(EndpointContract endpoint) {
        return new Builder(endpoint, HttpMethod.DELETE);
    }

    public static Builder of(EndpointContract endpoint, HttpMethod method) {
        return new Builder(endpoint, method);
    }

    public EndpointContract endpoint() {
        return endpoint;
    }

    public HttpMethod method() {
        return method;
    }

    public Map<String, Object> pathParams() {
        return pathParams;
    }

    public Map<String, Object> queryParams() {
        return queryParams;
    }

    // Headers set on this request; they win over framework and auth headers
    public Map<String, String> headers() {
        return headers;
    }

    // Header names (lower case) removed from the final header set
    public Set<String> removedHeaders() {
        return removedHeaders;
    }

    public Optional<Object> body() {
        return Optional.ofNullable(body);
    }

    // True when the auth provider should attach credentials
    public boolean authenticated() {
        return authenticated;
    }

    @Override
    public String toString() {
        return method + " " + endpoint.service().serviceName() + endpoint.path() + (authenticated ? "" : " (no auth)");
    }

    /** Builds an {@link ApiRequest}; {@link #build()} checks the path parameters and the method against the endpoint. */
    public static final class Builder {

        private final EndpointContract endpoint;
        private final HttpMethod method;
        private final Map<String, Object> pathParams = new LinkedHashMap<>();
        private final Map<String, Object> queryParams = new LinkedHashMap<>();
        private final Map<String, String> headers = new LinkedHashMap<>();
        private final Set<String> removedHeaders = new LinkedHashSet<>();
        private Object body;
        private boolean authenticated;
        private boolean outsideContract;

        private Builder(EndpointContract endpoint, HttpMethod method) {
            this.endpoint = Objects.requireNonNull(endpoint, "endpoint");
            this.method = Objects.requireNonNull(method, "method");
            this.authenticated = endpoint.authenticationRequired();
        }

        public Builder pathParam(String name, Object value) {
            pathParams.put(requireName(name, "path parameter"), Objects.requireNonNull(value, "value of path parameter " + name));
            return this;
        }

        // Adds a query parameter; a null value is rejected so a missing filter is never sent as the text "null"
        public Builder query(String name, Object value) {
            queryParams.put(requireName(name, "query parameter"), Objects.requireNonNull(value, "value of query parameter " + name));
            return this;
        }

        public Builder queries(Map<String, ?> values) {
            values.forEach(this::query);
            return this;
        }

        public Builder header(String name, String value) {
            headers.put(requireName(name, "header"), Objects.requireNonNull(value, "value of header " + name));
            removedHeaders.remove(name.toLowerCase(Locale.ROOT));
            return this;
        }

        // Removes the header from the final set, wherever it came from (framework, auth provider or this request)
        public Builder withoutHeader(String name) {
            String lower = requireName(name, "header").toLowerCase(Locale.ROOT);
            headers.keySet().removeIf(existing -> existing.toLowerCase(Locale.ROOT).equals(lower));
            removedHeaders.add(lower);
            return this;
        }

        // Request body: a Map or POJO is sent as JSON, a String as-is (e.g. deliberately malformed JSON)
        public Builder body(Object value) {
            this.body = Objects.requireNonNull(value, "body");
            return this;
        }

        // Sends without credentials, e.g. to prove an endpoint rejects anonymous callers
        public Builder withoutAuth() {
            this.authenticated = false;
            return this;
        }

        // Allows a method the endpoint does not declare, for method-tampering checks
        public Builder outsideContract() {
            this.outsideContract = true;
            return this;
        }

        public ApiRequest build() {
            if (!outsideContract && !endpoint.allowedMethods().contains(method)) {
                throw new IllegalArgumentException(method + " is not an allowed method of " + endpoint.path() + " (allowed: "
                        + endpoint.allowedMethods() + "). Use outsideContract() for a deliberate method-tampering request.");
            }
            PathTemplate.requireComplete(endpoint.path(), pathParams);
            return new ApiRequest(this);
        }

        private static String requireName(String name, String what) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException(what + " name must not be blank");
            }
            return name;
        }
    }
}
