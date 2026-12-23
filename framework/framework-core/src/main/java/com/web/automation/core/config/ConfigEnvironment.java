package com.web.automation.core.config;

import com.web.automation.core.config.source.YamlFlattener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Everything the configuration loader reads from the outside world, gathered in one place so tests can
 * replace it: the class loader, JVM system properties, process environment variables and the local secrets file.
 */
public final class ConfigEnvironment {

    public static final String SECRETS_FILE_NAME = ".taf-secrets.yml";
    public static final String SECRETS_FILE_PROPERTY = "taf.secrets.file";
    public static final String SECRETS_FILE_ENV = "TAF_SECRETS_FILE";
    private static final int MAX_PARENT_LEVELS = 6;

    private final ClassLoader classLoader;
    private final Function<String, String> systemProperties;
    private final Function<String, String> environment;
    private final Supplier<Map<String, String>> secretsFile;

    public ConfigEnvironment(ClassLoader classLoader, Function<String, String> systemProperties,
                             Function<String, String> environment, Supplier<Map<String, String>> secretsFile) {
        this.classLoader = classLoader;
        this.systemProperties = systemProperties;
        this.environment = environment;
        this.secretsFile = secretsFile;
    }

    // The real JVM: context class loader, System properties, System environment and the discovered secrets file
    public static ConfigEnvironment system() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = ConfigEnvironment.class.getClassLoader();
        }
        Function<String, String> properties = System::getProperty;
        Function<String, String> variables = System::getenv;
        return new ConfigEnvironment(loader, properties, variables, memoize(() -> loadSecretsFile(properties, variables)));
    }

    public ClassLoader classLoader() {
        return classLoader;
    }

    public Function<String, String> systemProperties() {
        return systemProperties;
    }

    public Function<String, String> environment() {
        return environment;
    }

    // Looks up a secret: environment variable TAF_SECRET_NAME first, then the secrets file; null when absent
    public String secret(String name) {
        String fromEnvironment = environment.apply(PlaceholderResolver.SECRET_ENV_PREFIX + name);
        return fromEnvironment != null ? fromEnvironment : secretsFile.get().get(name);
    }

    // Builds the resolver that expands ${secret:...} and ${env:...} for one run
    public PlaceholderResolver placeholderResolver() {
        return new PlaceholderResolver(environment, this::secret);
    }

    // Finds and parses the local secrets file; an explicitly named file must exist, a discovered one is optional
    private static Map<String, String> loadSecretsFile(Function<String, String> properties, Function<String, String> variables) {
        String explicit = properties.apply(SECRETS_FILE_PROPERTY);
        if (explicit == null || explicit.isBlank()) {
            explicit = variables.apply(SECRETS_FILE_ENV);
        }
        if (explicit != null && !explicit.isBlank()) {
            Path file = Paths.get(explicit);
            if (!Files.isRegularFile(file)) {
                throw new ConfigException("Secrets file '" + explicit + "' (from " + SECRETS_FILE_PROPERTY + " / " + SECRETS_FILE_ENV
                        + ") does not exist.");
            }
            return parse(file);
        }
        Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        for (int level = 0; level <= MAX_PARENT_LEVELS && dir != null; level++, dir = dir.getParent()) {
            Path candidate = dir.resolve(SECRETS_FILE_NAME);
            if (Files.isRegularFile(candidate)) {
                return parse(candidate);
            }
        }
        return Collections.emptyMap();
    }

    private static Map<String, String> parse(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return Collections.unmodifiableMap(YamlFlattener.flatten(file.toString(), in));
        } catch (IOException e) {
            throw new ConfigException("Cannot read secrets file '" + file + "': " + e.getMessage(), e);
        }
    }

    // Runs the supplier once, safely across threads
    private static <T> Supplier<T> memoize(Supplier<T> delegate) {
        return new Supplier<>() {
            private volatile T value;

            @Override
            public T get() {
                T result = value;
                if (result == null) {
                    synchronized (this) {
                        result = value;
                        if (result == null) {
                            result = delegate.get();
                            value = result;
                        }
                    }
                }
                return result;
            }
        };
    }
}
