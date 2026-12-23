package com.web.automation.droplink_web.api.pairing.pages;

import com.web.automation.droplink_web.constants.CloseCodes;
import com.web.automation.droplink_web.constants.ServerErrors;
import com.web.automation.droplink_web.helpers.PairedDevices;
import com.web.automation.droplink_web.helpers.SignallingDevice;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.droplink_web.models.ServerMessage;
import com.web.automation.utils.Verify;

/** How two devices meet through a code, and what stops a third. */
public class PairingApiFlow {

    private final SignallingServer server;

    public PairingApiFlow(SignallingServer server) {
        this.server = server;
    }

    // The creator answers a request that is not the one waiting: nobody is let in and the real one still can be
    public void verifyStaleRequestLetsNobodyIn(String staleRequestId) {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect()) {
            joiner.askToJoin(creator.createRoom().text("code"));
            String requestId = creator.expect("join_request").text("request_id");

            creator.send(ClientMessage.approve(staleRequestId));
            creator.expectError(ServerErrors.REQUEST_GONE);
            joiner.ping(); // answered with pong and nothing else, so no "joined" was sent

            creator.send(ClientMessage.approve(requestId));
            creator.expect("joined");
            joiner.expect("joined");
        }
    }

    public void verifyThirdDeviceIsTurnedAway() {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect();
             SignallingDevice third = server.connect()) {
            String code = creator.createRoom().text("code");
            joiner.askToJoin(code);
            third.send(ClientMessage.join(code));
            third.expectError(ServerErrors.ROOM_BUSY);
            third.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }

    // Apart from the connection's own id, the answers must not tell a code that never existed from one that did
    public void verifyDeadCodesGiveOneAnswer(String unknownCode) {
        ServerMessage unknown = refusedJoin(unknownCode);
        verifySameAnswer("used", unknown, refusedJoinAfterUse());
        verifySameAnswer("left", unknown, refusedJoin(codeOfRoomLeftByItsCreator()));
    }

    private ServerMessage refusedJoinAfterUse() {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect()) {
            return refusedJoin(PairedDevices.pair(creator, joiner).code()); // while the two are still connected
        }
    }

    private String codeOfRoomLeftByItsCreator() {
        try (SignallingDevice creator = server.connect()) {
            String code = creator.createRoom().text("code");
            creator.leave();
            creator.expectClose(CloseCodes.NORMAL);
            return code;
        }
    }

    private ServerMessage refusedJoin(String code) {
        try (SignallingDevice device = server.connect()) {
            device.send(ClientMessage.join(code));
            ServerMessage error = device.expectError(ServerErrors.ROOM_NOT_FOUND);
            device.expectClose(CloseCodes.POLICY_VIOLATION);
            return error;
        }
    }

    private static void verifySameAnswer(String kind, ServerMessage unknown, ServerMessage other) {
        Verify.equals("Answer to a code that was " + kind, unknown.fieldsWithout("conn_id").toString(), other.fieldsWithout("conn_id").toString());
    }
}
