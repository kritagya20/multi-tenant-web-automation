package com.web.automation.droplink_web.constants;

/** The {@code code} of the server's {@code error} message, as written in Droplink's protocol. */
public final class ServerErrors {

    private ServerErrors() {
    }

    public static final String BAD_MESSAGE = "bad_message";
    public static final String WRONG_VERSION = "wrong_version";
    public static final String WRONG_STEP = "wrong_step";
    public static final String ROOM_NOT_FOUND = "room_not_found";
    public static final String ROOM_BUSY = "room_busy";
    public static final String REQUEST_GONE = "request_gone";
    public static final String REPLACED = "replaced";
    public static final String TOO_MANY_JOINS = "too_many_joins";
    public static final String TOO_MANY_NEW_ROOMS = "too_many_new_rooms";
}
