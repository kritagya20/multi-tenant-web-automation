package com.web.automation.reporting.json.models;

import java.time.Instant;

// Represents a network API response (XHR / Fetch) captured during test execution.
public class ApiModel {

    /** type of calls a test sent itself through the REST client (framework-api); other types were captured from a browser */
    public static final String TYPE_REST = "REST";

    public String url;
    public int statusCode;
    public double durationMs;
    public String type; // XHR or Fetch
    public String method; // HTTP method when known (REST calls); null for browser-captured calls
    public Instant timestamp;
    public String browser;
    public boolean isError; // status >= 400 or status == 0
    public boolean isSlow;  // durationMs > framework.slowApiThresholdMs of the run (framework.yml: 200ms)
    public String responseMessage; // HTTP status message or captured error payload
    public String correlationId; // correlation/trace id from response header (for dev telescope lookup); "-" if absent
    public int stepIndex = -1; // index into the test's steps[] of the step this call occurred within (-1 = before the first logged step)
}
