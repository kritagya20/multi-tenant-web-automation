package com.web.automation.api.websocket;

/** The server answered the WebSocket handshake with an ordinary HTTP status instead of opening the connection. */
public class WebSocketRefusedException extends RuntimeException {

    private final int statusCode;

    public WebSocketRefusedException(String url, int statusCode, Throwable cause) {
        super("WebSocket " + url + " was refused with HTTP " + statusCode, cause);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
