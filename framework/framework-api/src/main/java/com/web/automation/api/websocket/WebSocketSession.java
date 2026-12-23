package com.web.automation.api.websocket;

import com.web.automation.api.capture.Redaction;
import com.web.automation.api.http.ApiConnectionException;
import com.web.automation.core.config.SecretText;
import com.web.automation.utils.logger.LoggerUtils;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One open WebSocket, used from the test's thread: send, wait for the next message, wait for the close code. Open it
 * with {@link WebSocketClient#connect} in a try-with-resources block. Messages are logged masked when they are sent and
 * when the test reads them, so the log follows the order of the test's story.
 */
public final class WebSocketSession implements AutoCloseable {

    private static final int LOGGED_CHARS = 500;

    private final WebSocket webSocket;
    private final WebSocketInbox inbox;
    private final Duration timeout;
    private final Set<String> maskedFields;

    WebSocketSession(WebSocket webSocket, WebSocketInbox inbox, Duration timeout, Set<String> maskedFields) {
        this.webSocket = webSocket;
        this.inbox = inbox;
        this.timeout = timeout;
        this.maskedFields = maskedFields;
    }

    // Sends the text exactly as given, also when it is not valid JSON
    public void send(String text) {
        LoggerUtils.info("WebSocket sent: " + loggable(text, maskedFields));
        try {
            webSocket.sendText(text, true).join();
        } catch (CompletionException e) {
            throw new ApiConnectionException("The WebSocket message could not be sent: " + e.getCause(), e.getCause());
        }
    }

    public void sendBinary(byte[] bytes) {
        LoggerUtils.info("WebSocket sent: " + bytes.length + " binary byte(s)");
        try {
            webSocket.sendBinary(ByteBuffer.wrap(bytes), true).join();
        } catch (CompletionException e) {
            throw new ApiConnectionException("The WebSocket bytes could not be sent: " + e.getCause(), e.getCause());
        }
    }

    // The next message not read yet, waiting up to framework.api.readTimeoutMs
    public String awaitMessage() {
        String text = inbox.awaitMessage(timeout);
        LoggerUtils.info("WebSocket received: " + loggable(text, maskedFields));
        return text;
    }

    // The close code of the server, waiting up to framework.api.readTimeoutMs
    public int awaitCloseCode() {
        int code = inbox.awaitCloseCode(timeout);
        LoggerUtils.info("WebSocket closed by the server with code " + code);
        return code;
    }

    public boolean hasUnreadMessage() {
        return inbox.hasUnreadMessage();
    }

    // Drops the connection at once, as a lost network does; safe to call twice
    @Override
    public void close() {
        webSocket.abort();
    }

    // The text as it may be logged: masked like a REST body, the given fields masked as well, and cut to a readable length
    static String loggable(String text, Set<String> maskedFields) {
        String masked = Redaction.body(text);
        for (String field : maskedFields) {
            Pattern value = Pattern.compile("(\"" + Pattern.quote(field) + "\"\\s*:\\s*\")([^\"]*)");
            masked = value.matcher(masked).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + SecretText.maskValue(field, m.group(2))));
        }
        return Redaction.truncate(masked, LOGGED_CHARS);
    }
}
