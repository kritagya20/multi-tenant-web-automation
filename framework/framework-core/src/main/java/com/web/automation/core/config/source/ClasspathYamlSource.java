package com.web.automation.core.config.source;

import com.web.automation.core.config.ConfigException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A YAML file on the classpath. Exactly one file may match the resource path: two modules shipping
 * the same path would make the result depend on classpath order, so that is reported as an error.
 */
public final class ClasspathYamlSource implements ConfigSource {

    private final String resource;
    private final boolean required;
    private final ClassLoader classLoader;

    public ClasspathYamlSource(String resource, boolean required, ClassLoader classLoader) {
        this.resource = resource;
        this.required = required;
        this.classLoader = classLoader;
    }

    @Override
    public String name() {
        return "classpath:" + resource;
    }

    @Override
    public boolean required() {
        return required;
    }

    @Override
    public Optional<Map<String, String>> read() {
        List<URL> matches = locate();
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        if (matches.size() > 1) {
            throw new ConfigException("Configuration file '" + resource + "' exists " + matches.size()
                    + " times on the classpath, so the result would depend on classpath order: " + matches
                    + ". Keep one copy.");
        }
        try (InputStream in = matches.get(0).openStream()) {
            return Optional.of(YamlFlattener.flatten(name(), in));
        } catch (IOException e) {
            throw new ConfigException("Cannot read configuration file '" + resource + "': " + e.getMessage(), e);
        }
    }

    private List<URL> locate() {
        try {
            return new ArrayList<>(Collections.list(classLoader.getResources(resource)));
        } catch (IOException e) {
            throw new ConfigException("Cannot search the classpath for '" + resource + "': " + e.getMessage(), e);
        }
    }
}
