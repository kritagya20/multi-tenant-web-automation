package com.web.automation.api.websocket;

import org.testng.Assert;
import org.testng.annotations.Test;

public class WebSocketClientTest {

    @Test
    public void readsHttpAsWsAndHttpsAsWss() {
        Assert.assertEquals(WebSocketClient.address("http://127.0.0.1:18080", "/ws").toString(), "ws://127.0.0.1:18080/ws");
        Assert.assertEquals(WebSocketClient.address("https://api.example.com/v1/", "/ws").toString(), "wss://api.example.com/v1/ws");
    }

    @Test
    public void refusesABaseUrlThatIsNotHttp() {
        Assert.expectThrows(IllegalArgumentException.class, () -> WebSocketClient.address("ftp://example.com", "/ws"));
        Assert.expectThrows(IllegalArgumentException.class, () -> WebSocketClient.address("example.com", "/ws"));
    }
}
