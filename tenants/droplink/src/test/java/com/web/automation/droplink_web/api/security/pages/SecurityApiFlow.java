package com.web.automation.droplink_web.api.security.pages;

import com.web.automation.api.client.ApiClient;
import com.web.automation.api.request.ApiRequest;
import com.web.automation.core.config.Config;
import com.web.automation.droplink_web.api.DroplinkServices;
import com.web.automation.droplink_web.api.SiteEndpoints;
import com.web.automation.utils.Verify;
import io.restassured.response.Response;

import java.util.Map;

/** The rules the browser is given together with the page. */
public class SecurityApiFlow {

    private final ApiClient client;
    private final String server;

    public SecurityApiFlow(ApiClient client, Config config) {
        this.client = client;
        this.server = DroplinkServices.SIGNALLING.resolve(config).baseUrl();
    }

    // "{server}" in an expected value stands for our server's address, "{socket}" for its WebSocket address
    public void verifyHeaders(Map<String, Object> expected) {
        Response page = client.send(ApiRequest.get(SiteEndpoints.HOME_PAGE).header("Accept", "text/html").build());
        Verify.numericEquals("Status of the page", "200", String.valueOf(page.getStatusCode()));
        expected.forEach((name, value) -> Verify.equals("Header " + name,
                String.valueOf(value).replace("{server}", server).replace("{socket}", server.replaceFirst("^http", "ws")), page.getHeader(name)));
    }
}
