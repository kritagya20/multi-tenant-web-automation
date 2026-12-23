package com.web.automation.core.config;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides which configuration values are secret and masks them for logs and error messages.
 * A key is secret when its last path segment names a credential. Values written as {@code ${secret:...}}
 * are treated as secret by {@link Config} regardless of the key name.
 */
public final class SecretMasker {

    private static final Pattern SENSITIVE_LAST_SEGMENT =
            Pattern.compile("(password|passwd|secret|token|key|passkey|credential|identifier)$");

    private SecretMasker() {
    }

    // True when the last segment of the dotted path names a credential (password, token, key, ...)
    public static boolean isSensitiveKey(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        String lower = path.toLowerCase(Locale.ROOT);
        String lastSegment = lower.substring(lower.lastIndexOf('.') + 1);
        return SENSITIVE_LAST_SEGMENT.matcher(lastSegment).find();
    }

    // Returns the value unchanged for a normal key and with its last characters masked (LogMasking) for a secret key
    public static String mask(String path, String value) {
        return isSensitiveKey(path) ? LogMasking.mask(value) : value;
    }
}
