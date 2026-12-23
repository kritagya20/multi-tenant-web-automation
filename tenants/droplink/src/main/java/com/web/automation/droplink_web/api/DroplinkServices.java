package com.web.automation.droplink_web.api;

import com.web.automation.api.service.ServiceRef;

/** What Droplink is served by, named as in {@code api.services.<name>.baseUrl}. */
public enum DroplinkServices implements ServiceRef {

    /** Pairs two browsers. */
    SIGNALLING("signalling"),
    /** Delivers the page. */
    SITE("site");

    private final String serviceName;

    DroplinkServices(String serviceName) {
        this.serviceName = serviceName;
    }

    @Override
    public String serviceName() {
        return serviceName;
    }
}
