package com.web.automation.api.http;

/** HTTP status codes used by API assertions and security rules. */
public final class StatusCode {

    private StatusCode() {
    }

    /** 200: successful GET, PUT or PATCH. */
    public static final int SUCCESS = 200;
    /** 201: resource created. */
    public static final int CREATED = 201;
    /** 202: accepted for asynchronous processing. */
    public static final int ACCEPTED = 202;
    /** 204: success without a body. */
    public static final int NO_CONTENT = 204;
    /** 301: permanent redirect. */
    public static final int MOVED_PERMANENTLY = 301;
    /** 304: cached resource unchanged. */
    public static final int NOT_MODIFIED = 304;
    /** 400: malformed request or missing field. */
    public static final int BAD_REQUEST = 400;
    /** 401: missing or invalid credentials. */
    public static final int UNAUTHORIZED = 401;
    /** 403: authenticated but not allowed. */
    public static final int FORBIDDEN = 403;
    /** 404: resource does not exist. */
    public static final int NOT_FOUND = 404;
    /** 405: endpoint exists, method not allowed. */
    public static final int METHOD_NOT_ALLOWED = 405;
    /** 409: state conflict, e.g. a duplicate. */
    public static final int CONFLICT = 409;
    /** 422: business validation failed. */
    public static final int UNPROCESSABLE_ENTITY = 422;
    /** 429: rate limit reached. */
    public static final int TOO_MANY_REQUESTS = 429;
    /** 500: unhandled server error. */
    public static final int SERVER_ERROR = 500;
    /** 502: invalid response from an upstream server. */
    public static final int BAD_GATEWAY = 502;
    /** 503: server unavailable. */
    public static final int SERVICE_UNAVAILABLE = 503;
    /** 504: upstream server timed out. */
    public static final int GATEWAY_TIMEOUT = 504;
}
