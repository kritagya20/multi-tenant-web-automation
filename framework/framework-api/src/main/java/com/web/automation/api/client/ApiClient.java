package com.web.automation.api.client;

import com.web.automation.api.request.ApiRequest;
import io.restassured.response.Response;

/** Sends {@link ApiRequest}s. Every call is logged, recorded for the report and returned unvalidated. */
public interface ApiClient {

    // Sends the request and returns the response, whatever its status; throws ApiConnectionException when no response arrived
    Response send(ApiRequest request);
}
