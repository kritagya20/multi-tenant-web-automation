package com.web.automation.api.capture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

/** Reads the fields the framework reports from a JSON response body: message, errors and correlation id. */
final class ResponseText {

    // Paths where backends put their correlation id, tried in order
    private static final List<String> CORRELATION_ID_PATHS = List.of("/correlation_id", "/meta/correlation_id", "/data/correlation_id");

    private static final ObjectMapper JSON = new ObjectMapper();

    private ResponseText() {
    }

    // The parsed body, or null when it is empty or not JSON
    static JsonNode parse(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return JSON.readTree(body);
        } catch (Exception e) {
            return null;
        }
    }

    // "message", followed by " | Errors: <errors>" when the body has an errors field; null when neither exists
    static String message(JsonNode body) {
        if (body == null || !body.isObject()) {
            return null;
        }
        String message = text(body.get("message"));
        JsonNode errors = body.get("errors");
        boolean hasErrors = errors != null && !errors.isNull() && !(errors.isContainerNode() && errors.isEmpty());
        if (!hasErrors) {
            return message;
        }
        return (message == null ? "" : message + " | ") + "Errors: " + errors;
    }

    // The correlation id in the body (first non-blank text at a known path), else the header value, else the id that was sent
    static String correlationId(JsonNode body, String headerValue, String sentId) {
        if (body != null) {
            for (String path : CORRELATION_ID_PATHS) {
                String value = text(body.at(path));
                if (value != null) {
                    return value;
                }
            }
        }
        if (headerValue != null && !headerValue.isBlank()) {
            return headerValue;
        }
        return sentId;
    }

    // Text of a node only when it is a non-blank string; objects, numbers and nulls are not ids or messages
    private static String text(JsonNode node) {
        if (node == null || !node.isTextual()) {
            return null;
        }
        String value = node.asText();
        return value.isBlank() ? null : value;
    }
}
