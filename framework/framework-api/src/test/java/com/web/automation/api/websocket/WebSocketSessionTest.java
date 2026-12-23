package com.web.automation.api.websocket;

import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.Set;

public class WebSocketSessionTest {

    private static final String MESSAGE = "{\"type\":\"created\",\"code\":\"ABCD1234\",\"token\":\"SECRETTOKEN99\"}";

    @Test
    public void masksTheNamedFieldsAsWellAsKnownSecrets() {
        String logged = WebSocketSession.loggable(MESSAGE, Set.of("code"));
        Assert.assertFalse(logged.contains("ABCD1234"), logged);
        Assert.assertFalse(logged.contains("SECRETTOKEN99"), logged);
        Assert.assertTrue(logged.contains("created"), logged);
    }

    @Test
    public void leavesOtherFieldsReadable() {
        Assert.assertTrue(WebSocketSession.loggable(MESSAGE, Set.of()).contains("ABCD1234"));
    }

    @Test
    public void logsTextThatIsNotJson() {
        Assert.assertEquals(WebSocketSession.loggable("{", Set.of("code")), "{");
    }
}
