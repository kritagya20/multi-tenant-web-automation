package com.web.automation.droplink_web.api.origin.pages;

import com.web.automation.api.websocket.WebSocketRequest;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.utils.Verify;

/** Who may open a connection at all: decided before the WebSocket opens, by an HTTP status. */
public class OriginApiFlow {

    private final SignallingServer server;

    public OriginApiFlow(SignallingServer server) {
        this.server = server;
    }

    public void verifyOurSite(int status) {
        verifyStatus("Our own site", status, server.request());
    }

    public void verifyOrigin(String origin, int status) {
        verifyStatus("Origin " + origin, status, server.requestWithoutOrigin().withHeader(SignallingServer.ORIGIN, origin));
    }

    public void verifyNoOrigin(int status) {
        verifyStatus("No origin", status, server.requestWithoutOrigin());
    }

    public void verifyClientAddress(String address, int status) {
        verifyStatus("Client address " + address, status, server.request().withHeader(SignallingServer.CLIENT_ADDRESS, address));
    }

    private void verifyStatus(String label, int expected, WebSocketRequest request) {
        Verify.numericEquals(label + ": handshake status", String.valueOf(expected), String.valueOf(server.handshakeStatus(request)));
    }
}
