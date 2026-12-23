package com.web.automation.api.http;

/** No response arrived for a call: connection refused, unknown host, timeout. The cause is the transport error. */
public class ApiConnectionException extends RuntimeException {

    public ApiConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
