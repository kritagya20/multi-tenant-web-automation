package com.web.automation.droplink_web.api.limits.pages;

import com.web.automation.droplink_web.constants.CloseCodes;
import com.web.automation.droplink_web.constants.ServerErrors;
import com.web.automation.droplink_web.helpers.ClientAddress;
import com.web.automation.droplink_web.helpers.SignallingDevice;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.api.websocket.WebSocketRequest;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.utils.Verify;

import java.util.ArrayList;
import java.util.List;

/** Uses up one allowance of one client address, then asks once more. Each check has an address of its own. */
public class LimitsApiFlow {

    private final SignallingServer server;

    public LimitsApiFlow(SignallingServer server) {
        this.server = server;
    }

    public void verifyJoinsAreLimited(int allowed, String unknownCode) {
        WebSocketRequest request = requestFromNewAddress();
        for (int join = 1; join <= allowed; join++) {
            verifyJoinEndsWith(request, unknownCode, ServerErrors.ROOM_NOT_FOUND);
        }
        verifyJoinEndsWith(request, unknownCode, ServerErrors.TOO_MANY_JOINS);
    }

    // Every join claims to be forwarded for somebody else, yet all count for the same client
    public void verifyForwardedForIsIgnored(int allowed, String unknownCode) {
        WebSocketRequest request = requestFromNewAddress();
        for (int join = 1; join <= allowed; join++) {
            verifyJoinEndsWith(forwardedForAnother(request), unknownCode, ServerErrors.ROOM_NOT_FOUND);
        }
        verifyJoinEndsWith(forwardedForAnother(request), unknownCode, ServerErrors.TOO_MANY_JOINS);
    }

    public void verifyNewRoomsAreLimited(int allowed) {
        WebSocketRequest request = requestFromNewAddress();
        for (int room = 1; room <= allowed; room++) {
            try (SignallingDevice creator = server.connect(request)) {
                creator.createRoom();
            }
        }
        try (SignallingDevice creator = server.connect(request)) {
            creator.send(ClientMessage.create());
            creator.expectError(ServerErrors.TOO_MANY_NEW_ROOMS);
            creator.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }

    public void verifyConnectionsAreLimited(int allowed, int refusedStatus) {
        WebSocketRequest request = requestFromNewAddress();
        List<SignallingDevice> open = new ArrayList<>();
        try {
            for (int connection = 1; connection <= allowed; connection++) {
                open.add(server.connect(request));
            }
            Verify.numericEquals("Status of one connection more", String.valueOf(refusedStatus), String.valueOf(server.handshakeStatus(request)));
        } finally {
            open.forEach(SignallingDevice::close);
        }
    }

    private void verifyJoinEndsWith(WebSocketRequest request, String code, String errorCode) {
        try (SignallingDevice device = server.connect(request)) {
            device.send(ClientMessage.join(code));
            device.expectError(errorCode);
            device.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }

    private WebSocketRequest requestFromNewAddress() {
        return server.request().withHeader(SignallingServer.CLIENT_ADDRESS, ClientAddress.random());
    }

    private static WebSocketRequest forwardedForAnother(WebSocketRequest request) {
        return request.withHeader(SignallingServer.FORWARDED_FOR, ClientAddress.random());
    }
}
