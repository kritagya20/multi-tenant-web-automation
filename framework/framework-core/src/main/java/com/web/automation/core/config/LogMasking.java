package com.web.automation.core.config;

import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;

import java.util.Optional;

/**
 * How a secret value is shown in logs and reports: only its last characters are replaced by the mask character, the rest
 * is printed as it is ({@code "9876543210"} -> {@code "987654****"}). A value no longer than the masked part is masked
 * whole. Read from the calling thread's run configuration (framework.yml, overridable per app or with
 * {@code -Dtaf.framework.logging.masking.*}):
 * <pre>
 * framework.logging.masking.enabled    true | false (false prints secrets as they are)
 * framework.logging.masking.lastChars  how many trailing characters are masked
 * framework.logging.masking.maskChar   the character that replaces them
 * </pre>
 * Not used for {@code LoggerUtils.debugger} lines: those show only with {@code debugger=true}, for local debugging, and
 * print the exact value.
 */
public final class LogMasking {

    public static final String ENABLED = "framework.logging.masking.enabled";
    public static final String LAST_CHARS = "framework.logging.masking.lastChars";
    public static final String MASK_CHAR = "framework.logging.masking.maskChar";

    // framework.yml's values, used only when no run is bound (configuration loading, a report written after the last <test> block)
    static final boolean WITHOUT_RUN_ENABLED = true;
    static final int WITHOUT_RUN_LAST_CHARS = 4;
    static final char WITHOUT_RUN_MASK_CHAR = '*';

    private LogMasking() {
    }

    // The value with its last characters masked, or unchanged when masking is off
    public static String mask(String value) {
        if (value == null || !enabled()) {
            return value;
        }
        int masked = Math.min(lastChars(), value.length());
        return value.substring(0, value.length() - masked) + String.valueOf(maskChar()).repeat(masked);
    }

    // True when the value already ends with the mask (so it is not masked twice)
    public static boolean isMasked(String value) {
        if (value == null || !enabled()) {
            return false;
        }
        String mask = String.valueOf(maskChar()).repeat(lastChars());
        return !mask.isEmpty() && value.endsWith(mask);
    }

    public static boolean enabled() {
        return setting(ENABLED).map(v -> parseBoolean(ENABLED, v)).orElse(WITHOUT_RUN_ENABLED);
    }

    public static int lastChars() {
        return setting(LAST_CHARS).map(LogMasking::parseLastChars).orElse(WITHOUT_RUN_LAST_CHARS);
    }

    public static char maskChar() {
        return setting(MASK_CHAR).map(LogMasking::parseMaskChar).orElse(WITHOUT_RUN_MASK_CHAR);
    }

    // Read with Config.get, not requireInt: Config masks values in its own error messages, which would come back here
    private static Optional<String> setting(String key) {
        RunContext run = RunContextHolder.currentOrNull();
        return run == null ? Optional.empty() : run.config().getNonBlank(key).map(String::trim);
    }

    private static boolean parseBoolean(String key, String value) {
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            throw new IllegalStateException("Config key '" + key + "' must be true or false but is '" + value + "'.");
        }
        return Boolean.parseBoolean(value);
    }

    private static int parseLastChars(String value) {
        try {
            int n = Integer.parseInt(value);
            if (n >= 0) {
                return n;
            }
        } catch (NumberFormatException ignored) {
            // reported below
        }
        throw new IllegalStateException("Config key '" + LAST_CHARS + "' must be a whole number of 0 or more but is '" + value + "'.");
    }

    private static char parseMaskChar(String value) {
        if (value.length() != 1) {
            throw new IllegalStateException("Config key '" + MASK_CHAR + "' must be one character but is '" + value + "'.");
        }
        return value.charAt(0);
    }
}
