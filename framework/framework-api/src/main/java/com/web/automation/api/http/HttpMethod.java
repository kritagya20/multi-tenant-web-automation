package com.web.automation.api.http;

/** The HTTP methods the framework sends. */
public enum HttpMethod {

    GET(false),
    POST(true),
    PUT(true),
    PATCH(true),
    DELETE(true);

    private final boolean changesState;

    HttpMethod(boolean changesState) {
        this.changesState = changesState;
    }

    // True for methods that may change data on the server (everything except GET)
    public boolean changesState() {
        return changesState;
    }

    // True for methods that normally carry a request body
    public boolean hasBody() {
        return this == POST || this == PUT || this == PATCH;
    }
}
