package com.web.automation.api.auth;

import com.web.automation.api.request.ApiRequest;

import java.util.Map;

/**
 * Supplies the tenant- and app-specific headers of a request (device tokens, bearer tokens, location ids). The framework
 * knows no header names of any backend; each tenant implements this in its tenant module, typically as an immutable
 * session object created by a login. Implementations must be thread-safe and must not log secret values.
 */
public interface ApiAuthProvider {

    /** Adds no headers; for public endpoints and for tests of anonymous access. */
    ApiAuthProvider NONE = request -> Map.of();

    /**
     * Headers for this request. {@link ApiRequest#authenticated()} tells whether credentials are wanted; a provider may
     * still return headers every call needs (for example a device token) when it is false.
     */
    Map<String, String> headers(ApiRequest request);
}
