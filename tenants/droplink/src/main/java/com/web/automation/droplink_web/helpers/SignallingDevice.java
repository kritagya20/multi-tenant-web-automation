package com.web.automation.droplink_web.helpers;

import com.web.automation.api.websocket.WebSocketSession;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.droplink_web.models.ServerMessage;
import com.web.automation.utils.Verify;

/**
 * One device talking to the server without a browser. Each method is one thing a device does and returns the server's
 * answer, so a test reads like the conversation. Closing it drops the connection, as a lost network does.
 */
public final class SignallingDevice implements AutoCloseable {

    // Sent whenever the other device connects or drops, so it can arrive between any two other messages
    private static final String PEER_STATUS = "peer_status";

    private final WebSocketSession session;

    SignallingDevice(WebSocketSession session) {
        this.session = session;
    }

    public ServerMessage createRoom() {
        send(ClientMessage.create());
        return expect("created");
    }

    // Asks to be let in; the creator then receives a join_request
    public ServerMessage askToJoin(String code) {
        send(ClientMessage.join(code));
        return expect("join_waiting");
    }

    public ServerMessage rejoin(String code, String token) {
        send(ClientMessage.rejoin(code, token));
        return expect("rejoined");
    }

    // Any message proves to the server that the last answer arrived
    public void ping() {
        send(ClientMessage.ping());
        expect("pong");
    }

    public void leave() {
        send(ClientMessage.leave());
    }

    public void send(ClientMessage message) {
        session.send(message.json());
    }

    // Sends text that need not be a valid message
    public void sendRaw(String text) {
        session.send(text);
    }

    public void sendBinary(byte[] bytes) {
        session.sendBinary(bytes);
    }

    // The next message, which must be of this type
    public ServerMessage expect(String type) {
        ServerMessage message = nextMessage();
        Verify.equals("Message type", type, message.type());
        return message;
    }

    // The next message, which must be an error with this code
    public ServerMessage expectError(String code) {
        ServerMessage error = expect("error");
        Verify.equals("Error code", code, error.text("code"));
        return error;
    }

    public void expectClose(int closeCode) {
        Verify.equals("Close code", String.valueOf(closeCode), String.valueOf(session.awaitCloseCode()));
    }

    // The connection closes and the server gives no reason in a message
    public void expectCloseWithoutMessage(int closeCode) {
        expectClose(closeCode);
        Verify.isFalse("No message arrives before the close", session.hasUnreadMessage());
    }

    @Override
    public void close() {
        session.close();
    }

    private ServerMessage nextMessage() {
        ServerMessage message = new ServerMessage(session.awaitMessage());
        while (PEER_STATUS.equals(message.type())) {
            message = new ServerMessage(session.awaitMessage());
        }
        return message;
    }
}
