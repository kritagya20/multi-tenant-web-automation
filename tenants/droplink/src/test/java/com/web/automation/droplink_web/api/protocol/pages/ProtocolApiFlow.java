package com.web.automation.droplink_web.api.protocol.pages;

import com.web.automation.droplink_web.constants.CloseCodes;
import com.web.automation.droplink_web.constants.ServerErrors;
import com.web.automation.droplink_web.helpers.SignallingDevice;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.droplink_web.models.ServerMessage;
import com.web.automation.utils.Verify;

import java.nio.charset.StandardCharsets;

/** Single messages on a new connection: what the server answers and how it closes. */
public class ProtocolApiFlow {

    private final SignallingServer server;

    public ProtocolApiFlow(SignallingServer server) {
        this.server = server;
    }

    // The lives are counted down from the moment the room exists, so each may already be one second shorter
    public void verifyNewRoom(int codeLength, int tokenLength, int codeLifeSeconds, int roomLifeSeconds) {
        try (SignallingDevice creator = server.connect()) {
            ServerMessage room = creator.createRoom();
            Verify.numericEquals("Length of the code", String.valueOf(codeLength), String.valueOf(room.text("code").length()));
            Verify.numericEquals("Length of the token", String.valueOf(tokenLength), String.valueOf(room.text("token").length()));
            verifyLife("Life of the code", codeLifeSeconds, room.number("code_expires_in"));
            verifyLife("Life of the room", roomLifeSeconds, room.number("room_expires_in"));
        }
    }

    public void verifyTextIsRefused(String text, String errorCode) {
        try (SignallingDevice device = server.connect()) {
            device.sendRaw(text);
            device.expectError(errorCode);
            device.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }

    public void verifyBinaryIsRefused(String content) {
        try (SignallingDevice device = server.connect()) {
            device.sendBinary(content.getBytes(StandardCharsets.UTF_8));
            device.expectError(ServerErrors.BAD_MESSAGE);
            device.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }

    public void verifyTooLargeMessageCloses(int codeLength) {
        try (SignallingDevice device = server.connect()) {
            device.send(ClientMessage.join("A".repeat(codeLength)));
            device.expectCloseWithoutMessage(CloseCodes.TOO_LARGE);
        }
    }

    private static void verifyLife(String label, int expectedSeconds, int actualSeconds) {
        Verify.isTrue(label + " is " + expectedSeconds + " s or one second less, was " + actualSeconds + " s",
                actualSeconds == expectedSeconds || actualSeconds == expectedSeconds - 1);
    }
}
