package com.web.automation.api.websocket;

import com.web.automation.api.service.ServiceRef;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The opening of one WebSocket: the service, the path below its base URL and the headers of the handshake. Immutable;
 * {@link #withHeader} and {@link #maskingField} return a copy. No {@code Origin} is sent unless a test sets one, because a browser always sends
 * it and a server may refuse a connection without it.
 */
public final class WebSocketRequest {

    private final ServiceRef service;
    private final String path;
    private final Map<String, String> headers;
    private final Set<String> maskedFields;

    private WebSocketRequest(ServiceRef service, String path, Map<String, String> headers, Set<String> maskedFields) {
        this.service = Objects.requireNonNull(service, "service");
        this.path = Objects.requireNonNull(path, "path");
        this.headers = Collections.unmodifiableMap(headers);
        this.maskedFields = Collections.unmodifiableSet(maskedFields);
    }

    public static WebSocketRequest to(ServiceRef service, String path) {
        return new WebSocketRequest(service, path, new LinkedHashMap<>(), new LinkedHashSet<>());
    }

    // A copy with one more handshake header; a header set twice keeps the last value
    public WebSocketRequest withHeader(String name, String value) {
        Map<String, String> next = new LinkedHashMap<>(headers);
        next.put(Objects.requireNonNull(name, "header name"), Objects.requireNonNull(value, "value of header " + name));
        return new WebSocketRequest(service, path, next, maskedFields);
    }

    // A copy whose messages are logged with this JSON field masked too, for a secret whose name does not say it is one
    public WebSocketRequest maskingField(String name) {
        Set<String> next = new LinkedHashSet<>(maskedFields);
        next.add(Objects.requireNonNull(name, "field name"));
        return new WebSocketRequest(service, path, headers, next);
    }

    public ServiceRef service() {
        return service;
    }

    public String path() {
        return path;
    }

    public Map<String, String> headers() {
        return headers;
    }

    public Set<String> maskedFields() {
        return maskedFields;
    }
}
