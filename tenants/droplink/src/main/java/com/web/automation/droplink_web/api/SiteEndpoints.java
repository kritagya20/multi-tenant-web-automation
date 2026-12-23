package com.web.automation.droplink_web.api;

import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.endpoint.MethodStatuses;
import com.web.automation.api.endpoint.RateLimitProfile;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.service.ServiceRef;

import java.util.Set;

/** The page as a file, for what only its HTTP answer shows. */
public enum SiteEndpoints implements EndpointContract {

    HOME_PAGE("/");

    private final String path;
    private final MethodStatuses methods = MethodStatuses.of(HttpMethod.GET, 200, 304);

    SiteEndpoints(String path) {
        this.path = path;
    }

    @Override
    public ServiceRef service() {
        return DroplinkServices.SITE;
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
