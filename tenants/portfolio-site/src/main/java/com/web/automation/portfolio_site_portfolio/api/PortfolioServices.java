package com.web.automation.portfolio_site_portfolio.api;

import com.web.automation.api.service.ServiceRef;

/** What the portfolio app is served by, named as in {@code api.services.<name>.baseUrl}: only the static file server. */
public enum PortfolioServices implements ServiceRef {

    SITE("site");

    private final String serviceName;

    PortfolioServices(String serviceName) {
        this.serviceName = serviceName;
    }

    @Override
    public String serviceName() {
        return serviceName;
    }
}
