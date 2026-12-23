package com.web.automation.portfolio_site_portfolio.api;

import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.endpoint.MethodStatuses;
import com.web.automation.api.endpoint.RateLimitProfile;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.service.ServiceRef;

import java.util.Set;

/**
 * The static files a visit to the site downloads; the load tests read them through the contract export. Every file
 * answers 200, or 304 when the browser sends the ETag of a copy that is still current. The names under
 * {@code assets/} carry a content hash that changes with every build, so they are a path parameter.
 */
public enum SiteFileEndpoints implements EndpointContract {

    HOME_PAGE("/"),
    ASSET("/assets/{file}"),
    SERVICE_WORKER("/sw.js"),
    VISITOR_STATS("/visitor-stats.json"),
    RESUME("/Resume_Kritagya_Singh_Chouhan.pdf");

    private final String path;
    private final MethodStatuses methods = MethodStatuses.of(HttpMethod.GET, 200, 304);

    SiteFileEndpoints(String path) {
        this.path = path;
    }

    @Override
    public ServiceRef service() {
        return PortfolioServices.SITE;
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
