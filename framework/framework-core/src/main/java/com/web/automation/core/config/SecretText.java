package com.web.automation.core.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Masks secrets inside free text before it reaches a log, report or workbook: JSON fields, query parameters of a URL,
 * form fields and {@code name=value} / {@code "name": "value"} pairs in any other text. Shared by the API capture and the
 * browser capture so both mask the same way.
 *
 * <p>Secret names are credentials (passwords, PINs, OTPs, CVV, secrets) and identifiers of a credential (tokens, JWTs,
 * session ids, API keys, cookies, Aadhaar, PAN, card numbers). Their values are masked the same way, by {@link LogMasking}:
 * the last characters are masked, the rest is printed as it is.</p>
 */
public final class SecretText {

    // Always fully masked
    private static final Set<String> CREDENTIAL_NAMES = Set.of("otp", "pin", "mpin", "cvv", "cvc", "passcode", "pwd", "passwd",
            "password", "secret", "credentials", "credential", "passkey");
    private static final String[] CREDENTIAL_SUFFIXES = {"password", "passwd", "pwd", "secret", "passkey", "passcode", "mpin", "cvv", "cvc",
            "credential", "credentials", "_otp", "-otp"};
    // Masked but the last four characters stay readable (value longer than eight characters)
    private static final Set<String> IDENTIFIER_NAMES = Set.of("authorization", "proxy-authorization", "cookie", "set-cookie", "jwt",
            "session", "sessionid", "session_id", "bearer", "auth", "signature", "aadhaar", "aadhar", "pan", "cardnumber", "card_number");
    private static final String[] IDENTIFIER_SUFFIXES = {"jwt", "sessionid", "session_id", "signature", "aadhaar", "aadhar"};
    // Header-like names whose value runs to the end of the line ("Authorization: Bearer abc.def")
    private static final Set<String> LINE_VALUE_NAMES = Set.of("authorization", "proxy-authorization", "cookie", "set-cookie");

    private static final ObjectMapper JSON = new ObjectMapper();
    // name, separator (= or :, optionally quoted), optional opening quote of the value, value up to the next quote, &, whitespace, comma, ; or }
    private static final Pattern PAIR = Pattern.compile("(\"?)([A-Za-z0-9_.\\-]+)(\"?\\s*[:=]\\s*)(\"?)([^\"&\\s,;}\\]]+)");
    // "Bearer <token>" / "Basic <token>" anywhere in text
    private static final Pattern SCHEME_TOKEN = Pattern.compile("(?i)\\b(Bearer|Basic)(\\s+)([A-Za-z0-9._~+/=\\-]{8,})");
    // A JWT (three base64url parts, the first starting with eyJ) with no name in front of it
    private static final Pattern LOOSE_JWT = Pattern.compile("\\beyJ[A-Za-z0-9_\\-]{5,}\\.[A-Za-z0-9_\\-]{5,}\\.[A-Za-z0-9_\\-]*");

    private SecretText() {
    }

    // True when a field, header or parameter of this name carries a credential or the identifier of one
    public static boolean isSecretName(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return isCredentialName(lower) || isIdentifierName(lower);
    }

    // The secret value with its last characters masked (LogMasking); a value that is already masked is left as it is
    public static String maskValue(String name, String value) {
        return LogMasking.isMasked(value) ? value : LogMasking.mask(value);
    }

    // The text with every secret value masked: JSON is parsed and re-written, anything else is masked pair by pair
    public static String mask(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                JsonNode root = JSON.readTree(trimmed);
                maskNode(root);
                return JSON.writeValueAsString(root);
            } catch (JsonProcessingException e) {
                // malformed JSON (for example a security payload): fall through to pair masking
            }
        }
        return maskPairs(maskLooseTokens(text));
    }

    // The URL with the values of secret query parameters masked; path and other parameters stay readable
    public static String maskUrl(String url) {
        if (url == null) {
            return null;
        }
        int query = url.indexOf('?');
        if (query < 0) {
            return url;
        }
        return url.substring(0, query + 1) + maskPairs(url.substring(query + 1));
    }

    // The text cut to maxChars, marked with the number of characters removed
    public static String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, maxChars) + "...[truncated " + (text.length() - maxChars) + " chars]";
    }

    private static boolean isCredentialName(String lower) {
        if (CREDENTIAL_NAMES.contains(lower) || lower.startsWith("otp") || lower.contains("password")) {
            return true;
        }
        for (String suffix : CREDENTIAL_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isIdentifierName(String lower) {
        if (IDENTIFIER_NAMES.contains(lower) || SecretMasker.isSensitiveKey(lower)) {
            return true;
        }
        for (String suffix : IDENTIFIER_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    // "Bearer <token>" and bare JWTs keep only their last four characters
    private static String maskLooseTokens(String text) {
        String scheme = replaceAll(SCHEME_TOKEN, text, m -> m.group(1) + m.group(2) + maskValue("token", m.group(3)));
        return replaceAll(LOOSE_JWT, scheme, m -> maskValue("jwt", m.group(0)));
    }

    private static String replaceAll(Pattern pattern, String text, Function<Matcher, String> replacement) {
        Matcher m = pattern.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(replacement.apply(m)));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String maskPairs(String text) {
        Matcher m = PAIR.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        int copied = 0;
        int from = 0;
        while (from < text.length() && m.find(from)) {
            String name = m.group(2);
            int valueStart = m.start(5);
            int valueEnd = m.end(5);
            if (isSecretName(name) && !LogMasking.isMasked(m.group(5))) {
                boolean quoted = !m.group(4).isEmpty();
                valueEnd = extendValue(text, valueEnd, name.toLowerCase(Locale.ROOT), quoted);
                out.append(text, copied, valueStart).append(maskValue(name, text.substring(valueStart, valueEnd)));
                copied = valueEnd;
            }
            from = Math.max(valueEnd, m.end());
        }
        out.append(text, copied, text.length());
        return out.toString();
    }

    // A secret value can hold spaces and separators: a quoted value runs to its closing quote, a header value to the end of
    // the line, a credential in a form or query string to the next & or line end
    private static int extendValue(String text, int end, String lowerName, boolean quoted) {
        if (quoted) {
            int close = text.indexOf('"', end);
            return close < 0 ? end : close;
        }
        if (LINE_VALUE_NAMES.contains(lowerName)) {
            return scanTo(text, end, "\r\n'\"");
        }
        if (isCredentialName(lowerName)) {
            return scanTo(text, end, "&\r\n'\"");
        }
        return end;
    }

    private static int scanTo(String text, int start, String stops) {
        int i = start;
        while (i < text.length() && stops.indexOf(text.charAt(i)) < 0) {
            i++;
        }
        return i;
    }

    private static void maskNode(JsonNode node) {
        if (node instanceof ObjectNode object) {
            Iterator<Map.Entry<String, JsonNode>> fields = object.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                JsonNode value = field.getValue();
                if (isSecretName(field.getKey()) && value.isValueNode() && !value.isNull()) {
                    field.setValue(TextNode.valueOf(maskValue(field.getKey(), value.asText())));
                } else if (value.isTextual()) {
                    field.setValue(TextNode.valueOf(maskLooseTokens(value.asText())));
                } else {
                    maskNode(value);
                }
            }
        } else if (node instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                JsonNode item = array.get(i);
                if (item.isTextual()) {
                    array.set(i, TextNode.valueOf(maskLooseTokens(item.asText())));
                } else {
                    maskNode(item);
                }
            }
        }
    }
}
