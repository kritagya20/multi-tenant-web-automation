package com.web.automation.droplink_web.constants;

/** WebSocket close codes the server uses (RFC 6455, section 7.4.1). */
public final class CloseCodes {

    private CloseCodes() {
    }

    /** The conversation is over: left, replaced by a newer connection, or the room closed. */
    public static final int NORMAL = 1000;
    /** The server refuses to go on with this connection. */
    public static final int POLICY_VIOLATION = 1008;
    /** The message was larger than the server reads. */
    public static final int TOO_LARGE = 1009;
}
