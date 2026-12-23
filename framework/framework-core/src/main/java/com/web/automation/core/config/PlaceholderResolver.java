package com.web.automation.core.config;

import java.util.regex.Pattern;
import java.util.function.Function;

/**
 * Expands {@code ${secret:NAME}} and {@code ${env:NAME}} inside a configuration value.
 * {@code $${} writes a literal {@code ${}. An unknown scheme, a malformed name, an unterminated
 * placeholder or a name with no value is an error that names the key and says where to supply the value.
 */
public final class PlaceholderResolver {

    public static final String SECRET_ENV_PREFIX = "TAF_SECRET_";

    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern SECRET_PLACEHOLDER = Pattern.compile("(?<!\\$)\\$\\{secret:");

    private final Function<String, String> environment;
    private final Function<String, String> secrets;

    /**
     * @param environment looks up an environment variable (null when absent)
     * @param secrets     looks up a secret by NAME (null when absent)
     */
    public PlaceholderResolver(Function<String, String> environment, Function<String, String> secrets) {
        this.environment = environment;
        this.secrets = secrets;
    }

    // True when the raw value reads a secret, so the resolved text must never be logged
    public static boolean containsSecretPlaceholder(String raw) {
        return raw != null && SECRET_PLACEHOLDER.matcher(raw).find();
    }

    // Expands every placeholder in raw; keyPath is only used to make error messages actionable
    public String resolve(String keyPath, String raw) {
        if (raw == null || raw.indexOf('$') < 0) {
            return raw;
        }
        StringBuilder out = new StringBuilder(raw.length());
        int i = 0;
        while (i < raw.length()) {
            if (raw.startsWith("$${", i)) {
                out.append("${");
                i += 3;
            } else if (raw.startsWith("${", i)) {
                int end = raw.indexOf('}', i + 2);
                if (end < 0) {
                    throw new ConfigException("Config key '" + keyPath + "' has an unterminated placeholder at position " + i
                            + ". Close it with '}' or write '$${' for a literal '${'.");
                }
                out.append(expand(keyPath, raw.substring(i + 2, end)));
                i = end + 1;
            } else {
                out.append(raw.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    // Expands one placeholder body such as "secret:DB_PASSWORD"
    private String expand(String keyPath, String body) {
        int colon = body.indexOf(':');
        if (colon <= 0 || colon == body.length() - 1) {
            throw new ConfigException("Config key '" + keyPath + "' has a malformed placeholder '${" + body
                    + "}'. Use ${secret:NAME} or ${env:NAME}.");
        }
        String scheme = body.substring(0, colon);
        String name = body.substring(colon + 1);
        if (!NAME.matcher(name).matches()) {
            throw new ConfigException("Config key '" + keyPath + "' has an invalid placeholder name '" + name
                    + "'. Names use letters, digits and underscore only.");
        }
        switch (scheme) {
            case "secret":
                return required(secrets.apply(name), keyPath, name, "secret", unresolvedSecretHint(name));
            case "env":
                return required(environment.apply(name), keyPath, name, "environment variable",
                        "Set the environment variable " + name + ".");
            default:
                throw new ConfigException("Config key '" + keyPath + "' uses the unknown placeholder scheme '" + scheme
                        + "'. Supported: secret, env.");
        }
    }

    private static String required(String value, String keyPath, String name, String kind, String hint) {
        if (value == null) {
            throw new ConfigException("Config key '" + keyPath + "' needs the " + kind + " '" + name + "' but it is not set. " + hint);
        }
        return value;
    }

    private static String unresolvedSecretHint(String name) {
        return "Set the environment variable " + SECRET_ENV_PREFIX + name
                + " or add the key '" + name + "' to the local secrets file (.taf-secrets.yml in the tenant folder, see tenants/README.md for the list of keys).";
    }
}
