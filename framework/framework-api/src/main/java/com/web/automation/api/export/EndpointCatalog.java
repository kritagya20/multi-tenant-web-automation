package com.web.automation.api.export;

import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.http.HttpMethod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Every {@link EndpointContract} enum found in class folders, as catalog entries keyed {@code <EnumSimpleName>.<CONSTANT>}
 * (e.g. {@code OrderEndpoints.ORDER}). Class folders are where the reactor puts module classes ({@code target/classes},
 * {@code target/test-classes}); nested enums count too. Jars from Maven repositories are never scanned, so only this repository's endpoints
 * appear. A class that cannot be loaded is skipped.
 */
public final class EndpointCatalog {

    private EndpointCatalog() {
    }

    // The catalog of every endpoint enum under the folders, sorted by key; fails when two enums share a simple name
    public static Map<String, Object> scan(List<Path> classFolders, ClassLoader loader) {
        Map<String, Object> catalog = new TreeMap<>();
        Map<String, String> owners = new TreeMap<>();
        for (Class<?> type : endpointEnums(classFolders, loader)) {
            String previous = owners.put(type.getSimpleName(), type.getName());
            if (previous != null && !previous.equals(type.getName())) {
                throw new IllegalStateException("Two endpoint enums are named " + type.getSimpleName() + ": " + previous + " and "
                        + type.getName() + ". Catalog keys use the simple name; rename one.");
            }
            for (Object constant : type.getEnumConstants()) {
                EndpointContract endpoint = (EndpointContract) constant;
                catalog.put(type.getSimpleName() + "." + ((Enum<?>) constant).name(), entry(endpoint, type));
            }
        }
        return catalog;
    }

    // One catalog entry: service, path, its parameters, auth, write flag, rate limit and one operation per method
    static Map<String, Object> entry(EndpointContract endpoint, Class<?> source) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("service", endpoint.service().serviceName());
        entry.put("path", endpoint.path());
        entry.put("pathParameters", endpoint.pathParameters());
        entry.put("authenticationRequired", endpoint.authenticationRequired());
        entry.put("write", endpoint.writes());
        entry.put("rateLimit", ordered("profile", endpoint.rateLimitProfile().name(), "maxRequests", endpoint.rateLimitProfile().maxRequests(),
                "windowSeconds", endpoint.rateLimitProfile().windowSeconds()));
        List<Map<String, Object>> operations = new ArrayList<>();
        for (HttpMethod method : HttpMethod.values()) {
            if (endpoint.allowedMethods().contains(method)) {
                Map<String, Object> operation = new LinkedHashMap<>();
                operation.put("method", method.name());
                operation.put("write", endpoint.changesState(method));
                operation.put("expected", endpoint.expectedStatuses(method).stream().sorted().toList());
                operations.add(operation);
            }
        }
        entry.put("operations", operations);
        entry.put("source", source.getName());
        return entry;
    }

    // A map that keeps the order its keys are given in (Map.of does not), so exported files are stable
    static Map<String, Object> ordered(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static List<Class<?>> endpointEnums(List<Path> classFolders, ClassLoader loader) {
        List<Class<?>> found = new ArrayList<>();
        for (Path folder : classFolders) {
            if (!Files.isDirectory(folder)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                    String name = folder.relativize(file).toString().replace('\\', '.').replace('/', '.').replaceAll("\\.class$", "");
                    try {
                        Class<?> type = Class.forName(name, false, loader);
                        if (type.isEnum() && EndpointContract.class.isAssignableFrom(type)) {
                            found.add(type);
                        }
                    } catch (ClassNotFoundException | LinkageError e) {
                        // not loadable with this class path (for example a class of an optional dependency): not an endpoint we can export
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot scan " + folder + ": " + e.getMessage(), e);
            }
        }
        return found;
    }
}
