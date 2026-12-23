package com.web.automation.droplink_web.api;

import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.endpoint.MethodStatuses;
import com.web.automation.api.endpoint.RateLimitProfile;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.service.ServiceRef;

import java.util.Set;

/** The plain HTTP side of the server. Everything else it does goes over the WebSocket (see SignallingServer). */
public enum ServerEndpoints implements EndpointContract {

    HEALTH("/health");

    private final String path;
    private final MethodStatuses methods = MethodStatuses.of(HttpMethod.GET, 200);

    ServerEndpoints(String path) {
        this.path = path;
    }

    @Override
    public ServiceRef service() {
        return DroplinkServices.SIGNALLING;
    }

    @Override
    public String path() {
        return path;
    }

    @Override
    public Set<HttpMethod> allowedMethods() {
        return methods.methods();
    }

    @Override
    public Set<Integer> expectedStatuses(HttpMethod method) {
        return methods.statuses(method);
    }

    @Override
    public boolean authenticationRequired() {
        return false;
    }

    @Override
    public RateLimitProfile rateLimitProfile() {
        return RateLimitProfile.HIGH;
    }
}
