package com.web.automation.droplink_web.helpers;

import com.web.automation.api.websocket.WebSocketClient;
import com.web.automation.api.websocket.WebSocketRequest;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.droplink_web.api.DroplinkServices;

import java.net.URI;

/** The WebSocket side of the server: how a browser on our site opens a connection, and the variations tests need. */
public final class SignallingServer {

    public static final String ORIGIN = "Origin";
    /** Set by Cloudflare for every live visitor; the server counts its limits by this address. */
    public static final String CLIENT_ADDRESS = "CF-Connecting-IP";
    public static final String FORWARDED_FOR = "X-Forwarded-For";

    private static final String PATH = "/ws";
    // The invite code lets a stranger ask to join, so it stays out of the log. The code of an error shares the name
    private static final String INVITE_CODE = "code";

    private final WebSocketClient client;
    private final String siteOrigin;

    // The origin is the scheme, host and port of the page, which is what a browser sends
    public SignallingServer(WebSocketClient client, URI page) {
        this.client = client;
        this.siteOrigin = page.getScheme() + "://" + page.getAuthority();
    }

    // The server of the run bound to the calling thread
    public static SignallingServer forCurrentRun() {
        return new SignallingServer(WebSocketClient.forCurrentRun(), URI.create(RunContextHolder.current().config().require("ui.baseUrl")));
    }

    // A connection request as a browser on our own site sends it
    public WebSocketRequest request() {
        return requestWithoutOrigin().withHeader(ORIGIN, siteOrigin);
    }

    public WebSocketRequest requestWithoutOrigin() {
        return WebSocketRequest.to(DroplinkServices.SIGNALLING, PATH).maskingField(INVITE_CODE);
    }

    // Connects a device from our own site
    public SignallingDevice connect() {
        return connect(request());
    }

    public SignallingDevice connect(WebSocketRequest request) {
        return new SignallingDevice(client.connect(request));
    }

    // Connects a device that counts as coming from the given address (local server only)
    public SignallingDevice connectFrom(String address) {
        return connect(request().withHeader(CLIENT_ADDRESS, address));
    }

    // 101 when the server lets the connection open, else the HTTP status it refuses with
    public int handshakeStatus(WebSocketRequest request) {
        return client.handshakeStatus(request);
    }
}
