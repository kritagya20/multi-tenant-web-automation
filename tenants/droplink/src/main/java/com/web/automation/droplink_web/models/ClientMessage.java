package com.web.automation.droplink_web.models;

import org.json.JSONObject;

/** A message a browser sends to the server. Every one carries the protocol version and a type. */
public final class ClientMessage {

    private static final int VERSION = 1;

    private final JSONObject fields;

    private ClientMessage(String type) {
        this.fields = new JSONObject().put("v", VERSION).put("type", type);
    }

    public static ClientMessage create() {
        return new ClientMessage("create");
    }

    public static ClientMessage join(String code) {
        return new ClientMessage("join").with("code", code);
    }

    public static ClientMessage rejoin(String code, String token) {
        return new ClientMessage("rejoin").with("code", code).with("token", token);
    }

    public static ClientMessage approve(String requestId) {
        return new ClientMessage("approve").with("request_id", requestId);
    }

    public static ClientMessage signal(String kind, String data) {
        return new ClientMessage("signal").with("kind", kind).with("data", data);
    }

    public static ClientMessage leave() {
        return new ClientMessage("leave");
    }

    public static ClientMessage ping() {
        return new ClientMessage("ping");
    }

    // The JSON sent over the connection
    public String json() {
        return fields.toString();
    }

    private ClientMessage with(String name, String value) {
        fields.put(name, value);
        return this;
    }
}
