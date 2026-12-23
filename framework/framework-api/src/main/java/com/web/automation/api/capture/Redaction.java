package com.web.automation.api.capture;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.web.automation.core.config.LogMasking;
import com.web.automation.core.config.SecretText;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Removes secrets from what is logged and reported about a call: header values that carry credentials, body fields named
 * like a credential (JSON, form and any other text) and secret query parameters of the URL. Each is masked by
 * {@link LogMasking} (its last characters masked, the rest printed as it is). The request that is sent is never changed.
 */
public final class Redaction {

    /** Longest body text kept per call in logs and reports. */
    public static final int MAX_BODY_CHARS = 2000;

    private static final Set<String> SENSITIVE_HEADERS = Set.of("authorization", "proxy-authorization", "cookie", "set-cookie");
    private static final String[] SENSITIVE_HEADER_PARTS = {"token", "secret", "password", "api-key", "apikey"};
    private static final Set<String> SENSITIVE_FIELDS = Set.of("otp");

    private static final ObjectMapper JSON = new ObjectMapper();
    // Two-space indent and \n line ends on every OS, so logs and reports look the same everywhere
    private static final DefaultPrettyPrinter PRETTY = new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n"));

    private Redaction() {
    }

    // True for headers that carry credentials: Authorization, cookies and anything named like a token, secret or key
    public static boolean isSensitiveHeader(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (SENSITIVE_HEADERS.contains(lower)) {
            return true;
        }
        for (String part : SENSITIVE_HEADER_PARTS) {
            if (lower.contains(part)) {
                return true;
            }
        }
        return false;
    }

    // True for JSON fields that carry credentials: password, token, secret, key, identifier, otp, ...
    public static boolean isSensitiveField(String name) {
        return SecretText.isSecretName(name) || SENSITIVE_FIELDS.contains(name.toLowerCase(Locale.ROOT));
    }

    // The value with its last characters masked (LogMasking)
    public static String maskKeepingTail(String value) {
        return LogMasking.mask(value);
    }

    // Copy of the headers with credential values masked, in the same order
    public static Map<String, String> headers(Map<String, String> headers) {
        Map<String, String> masked = new LinkedHashMap<>();
        headers.forEach((name, value) -> masked.put(name, isSensitiveHeader(name) ? maskKeepingTail(value) : value));
        return masked;
    }

    // The URL as logged and reported: values of secret query parameters (token, key, otp, ...) masked
    public static String url(String url) {
        return SecretText.maskUrl(url);
    }

    // The body with credential fields masked (JSON pretty-printed; form, text and malformed JSON pair by pair) and cut to MAX_BODY_CHARS
    public static String body(String body) {
        if (body == null || body.isBlank()) {
            return body;
        }
        return truncate(maskJsonFields(body), MAX_BODY_CHARS);
    }

    // Masks credential fields at any depth when the text is a JSON object or array; returns other text unchanged
    static String maskJsonFields(String text) {
        String trimmed = text.trim();
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) {
            return SecretText.mask(text);
        }
        try {
            JsonNode root = JSON.readTree(trimmed);
            mask(root);
            return JSON.writer(PRETTY).writeValueAsString(root);
        } catch (JsonProcessingException e) {
            // malformed JSON (security payloads send it on purpose): mask pair by pair
            return SecretText.mask(text);
        }
    }

    private static void mask(JsonNode node) {
        if (node instanceof ObjectNode object) {
            Iterator<Map.Entry<String, JsonNode>> fields = object.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if (isSensitiveField(field.getKey()) && field.getValue().isValueNode() && !field.getValue().isNull()) {
                    field.setValue(TextNode.valueOf(SecretText.maskValue(field.getKey(), field.getValue().asText())));
                } else {
                    mask(field.getValue());
                }
            }
        } else if (node instanceof ArrayNode array) {
            array.forEach(Redaction::mask);
        }
    }

    // The text cut to maxChars, marked with the number of characters removed
    public static String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, maxChars) + "...[truncated " + (text.length() - maxChars) + " chars]";
    }
}
