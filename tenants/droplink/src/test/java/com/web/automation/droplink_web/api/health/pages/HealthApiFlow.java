package com.web.automation.droplink_web.api.health.pages;

import com.web.automation.api.client.ApiClient;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.request.ApiRequest;
import com.web.automation.droplink_web.api.ServerEndpoints;
import com.web.automation.utils.Verify;
import io.restassured.response.Response;

/** The page a monitor asks to see whether the server is up. */
public class HealthApiFlow {

    private final ApiClient client;

    public HealthApiFlow(ApiClient client) {
        this.client = client;
    }

    public void verifyHealth(int status, String body) {
        Response response = client.send(ApiRequest.get(ServerEndpoints.HEALTH).build());
        verifyStatus("GET", status, response);
        Verify.equals("Body of /health", body, response.asString());
    }

    public void verifyMethodIsRefused(String method, int status) {
        verifyStatus(method, status, client.send(ApiRequest.of(ServerEndpoints.HEALTH, HttpMethod.valueOf(method)).outsideContract().build()));
    }

    private static void verifyStatus(String method, int expected, Response response) {
        Verify.numericEquals("Status of " + method + " /health", String.valueOf(expected), String.valueOf(response.getStatusCode()));
    }
}
