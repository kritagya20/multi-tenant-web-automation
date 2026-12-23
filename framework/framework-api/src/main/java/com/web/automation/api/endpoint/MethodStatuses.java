package com.web.automation.api.endpoint;

import com.web.automation.api.http.HttpMethod;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The methods an endpoint accepts and the statuses each answers on success, declared together so an endpoint enum can
 * implement {@link EndpointContract#allowedMethods()} and {@link EndpointContract#expectedStatuses(HttpMethod)} from one
 * value: {@code MethodStatuses.of(GET, 200).and(DELETE, 200, 204)}. Immutable; every method needs at least one status.
 */
public final class MethodStatuses {

    private final Map<HttpMethod, Set<Integer>> statuses;

    private MethodStatuses(Map<HttpMethod, Set<Integer>> statuses) {
        this.statuses = statuses;
    }

    // One method and its success statuses
    public static MethodStatuses of(HttpMethod method, int... expected) {
        return new MethodStatuses(new EnumMap<>(HttpMethod.class)).and(method, expected);
    }

    // A copy with one more method; a method declared twice or without statuses is a programming error
    public MethodStatuses and(HttpMethod method, int... expected) {
        if (method == null) {
            throw new IllegalArgumentException("method is null");
        }
        if (statuses.containsKey(method)) {
            throw new IllegalArgumentException(method + " is declared twice");
        }
        if (expected == null || expected.length == 0) {
            throw new IllegalArgumentException(method + " has no expected status");
        }
        Set<Integer> codes = new TreeSet<>();
        for (int code : expected) {
            if (code < 100 || code > 599) {
                throw new IllegalArgumentException(method + ": " + code + " is not an HTTP status");
            }
            codes.add(code);
        }
        Map<HttpMethod, Set<Integer>> next = new EnumMap<>(HttpMethod.class);
        next.putAll(statuses);
        next.put(method, Collections.unmodifiableSet(codes));
        return new MethodStatuses(next);
    }

    // The declared methods
    public Set<HttpMethod> methods() {
        return Collections.unmodifiableSet(EnumSet.copyOf(statuses.keySet()));
    }

    // Success statuses of a method; empty for a method the endpoint does not accept
    public Set<Integer> statuses(HttpMethod method) {
        return statuses.getOrDefault(method, Set.of());
    }
}
