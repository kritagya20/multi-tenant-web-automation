package com.web.automation.droplink_web.models;

import org.json.JSONObject;

import java.util.Map;
import java.util.TreeMap;

/** A message the server sent. */
public final class ServerMessage {

    private final JSONObject fields;

    public ServerMessage(String json) {
        this.fields = new JSONObject(json);
    }

    public String type() {
        return fields.getString("type");
    }

    public String text(String name) {
        return fields.getString(name);
    }

    public int number(String name) {
        return fields.getInt(name);
    }

    // Every field except one, in a fixed order, to compare two answers that may differ only there
    public Map<String, Object> fieldsWithout(String name) {
        Map<String, Object> rest = new TreeMap<>(fields.toMap());
        rest.remove(name);
        return rest;
    }
}
