package com.web.automation.api.websocket;

import com.web.automation.api.http.ApiConnectionException;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.http.WebSocket;
import java.time.Duration;

public class WebSocketInboxTest {

    private static final Duration SHORT = Duration.ofMillis(50);
    // The listener only asks its WebSocket for the next frame, so one that does nothing is enough
    private static final WebSocket SOCKET = (WebSocket) Proxy.newProxyInstance(WebSocketInboxTest.class.getClassLoader(),
            new Class<?>[]{WebSocket.class}, (proxy, method, args) -> null);

    @Test
    public void joinsTheFramesOfOneMessage() {
        WebSocketInbox inbox = new WebSocketInbox();
        inbox.onText(SOCKET, "first ", false);
        Assert.assertFalse(inbox.hasUnreadMessage());
        inbox.onText(SOCKET, "half", true);
        inbox.onText(SOCKET, "second", true);
        Assert.assertEquals(inbox.awaitMessage(SHORT), "first half");
        Assert.assertEquals(inbox.awaitMessage(SHORT), "second");
        Assert.assertFalse(inbox.hasUnreadMessage());
    }

    @Test
    public void messagesStayReadableAfterTheClose() {
        WebSocketInbox inbox = new WebSocketInbox();
        inbox.onText(SOCKET, "reason", true);
        inbox.onClose(SOCKET, 1008, "");
        Assert.assertEquals(inbox.awaitCloseCode(SHORT), 1008);
        Assert.assertTrue(inbox.hasUnreadMessage());
        Assert.assertEquals(inbox.awaitMessage(SHORT), "reason");
        Assert.assertFalse(inbox.hasUnreadMessage());
    }

    @Test
    public void aClosedConnectionNamesItsCodeEveryTime() {
        WebSocketInbox inbox = new WebSocketInbox();
        inbox.onClose(SOCKET, 1009, "");
        for (int call = 0; call < 2; call++) {
            ApiConnectionException failure = Assert.expectThrows(ApiConnectionException.class, () -> inbox.awaitMessage(SHORT));
            Assert.assertTrue(failure.getMessage().contains("1009"), failure.getMessage());
        }
    }

    @Test
    public void aBrokenConnectionHasNoCloseCode() {
        WebSocketInbox inbox = new WebSocketInbox();
        inbox.onError(SOCKET, new IOException("reset"));
        ApiConnectionException failure = Assert.expectThrows(ApiConnectionException.class, () -> inbox.awaitCloseCode(SHORT));
        Assert.assertTrue(failure.getMessage().contains("reset"), failure.getMessage());
    }

    @Test
    public void aSilentConnectionFailsWhenTheTimeIsOver() {
        WebSocketInbox inbox = new WebSocketInbox();
        Assert.expectThrows(ApiConnectionException.class, () -> inbox.awaitMessage(SHORT));
        Assert.expectThrows(ApiConnectionException.class, () -> inbox.awaitCloseCode(SHORT));
    }
}
