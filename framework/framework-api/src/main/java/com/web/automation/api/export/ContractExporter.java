package com.web.automation.api.export;

import com.web.automation.core.export.ExportFiles;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the contracts the load-test tools read instead of keeping their own copies: {@code endpoints.json} (every
 * {@code EndpointContract} enum in the given class folders) and {@code queries.json} (the parameters the Java binder
 * finds in each SQL file of the app module, see {@link QueryCatalog}). Neither holds a secret: endpoints and SQL are
 * code. Not environment specific. Session rules (header names, login) are not exported: each app's load code owns them.
 *
 * <p>Run through Maven in the tenant module: {@code mvn -pl tenants/<tenant> -am process-test-classes -Pexport-contracts -Dframework.skipTests -Dexport.app=<app>}.</p>
 */
public final class ContractExporter {

    public static final int SCHEMA_VERSION = 1;
    public static final String ENDPOINTS_FILE = "endpoints.json";
    public static final String QUERIES_FILE = "queries.json";
    static final String USAGE = "ContractExporter --classes <classpath|folder" + File.pathSeparator + "folder...> --queries <folder> --out <folder>";
    private static final List<String> ARGUMENTS = List.of("classes", "queries", "out");
    static final String CLASSPATH = "classpath";

    private ContractExporter() {
    }

    public static void main(String[] args) {
        Map<String, String> arguments = ExportFiles.arguments(args, ARGUMENTS, USAGE);
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        List<Path> folders = classFolders(arguments.get("classes"), loader);
        Path out = Path.of(arguments.get("out"));
        Instant now = Instant.now();
        Map<String, Object> endpoints = endpointsDocument(folders, loader, now);
        Map<String, Object> queries = queriesDocument(Path.of(arguments.get("queries")), now);
        ExportFiles.write(out.resolve(ENDPOINTS_FILE), endpoints, false);
        ExportFiles.write(out.resolve(QUERIES_FILE), queries, false);
        System.out.println("[export] " + ((Map<?, ?>) endpoints.get("endpoints")).size() + " endpoints and "
                + ((Map<?, ?>) queries.get("queries")).size() + " SQL files written to " + out.toAbsolutePath());
    }

    // The folders to scan: the given list, or with the value "classpath" every class folder on the class path (the reactor's modules)
    static List<Path> classFolders(String classes, ClassLoader loader) {
        List<Path> folders = new ArrayList<>();
        if (CLASSPATH.equals(classes.trim())) {
            try {
                for (URL root : Collections.list(loader.getResources(""))) {
                    if ("file".equals(root.getProtocol())) {
                        folders.add(Path.of(root.toURI()));
                    }
                }
            } catch (IOException | URISyntaxException e) {
                throw new IllegalStateException("Cannot list the class folders of the class path: " + e.getMessage(), e);
            }
            return folders;
        }
        for (String folder : classes.split(File.pathSeparator)) {
            if (!folder.isBlank()) {
                folders.add(Path.of(folder.trim()));
            }
        }
        return folders;
    }

    public static Map<String, Object> endpointsDocument(List<Path> classFolders, ClassLoader loader, Instant generatedAt) {
        Map<String, Object> document = header("endpoint-catalog", generatedAt);
        document.put("endpoints", EndpointCatalog.scan(classFolders, loader));
        return document;
    }

    // The SQL files of the app module (folder of queries/<feature>/*.sql) with the parameters the Java binder finds
    public static Map<String, Object> queriesDocument(Path queriesFolder, Instant generatedAt) {
        Map<String, Object> document = header("query-catalog", generatedAt);
        document.put("folder", queriesFolder.toAbsolutePath().normalize().toString().replace('\\', '/'));
        document.put("queries", QueryCatalog.scan(queriesFolder));
        return document;
    }

    private static Map<String, Object> header(String kind, Instant generatedAt) {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("schemaVersion", SCHEMA_VERSION);
        document.put("kind", kind);
        document.put("generatedAt", generatedAt.toString());
        return document;
    }
}
