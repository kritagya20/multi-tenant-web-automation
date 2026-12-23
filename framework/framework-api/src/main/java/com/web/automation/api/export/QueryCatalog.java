package com.web.automation.api.export;

import com.web.automation.database.query.NamedParameterSql;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * The SQL files of an app module ({@code src/test/resources/queries/<feature>/*.sql}) as the Java binder reads them:
 * for each file, the {@code :name} parameters {@link NamedParameterSql} finds, in order of first use. The load framework
 * reads the same files and compares its own parameter list with this one, so a file both sides accept is proven, and a
 * file one side reads differently (a {@code :name} inside a literal, a cast) is reported instead of binding wrong values.
 */
final class QueryCatalog {

    private QueryCatalog() {
    }

    // Every .sql under the folder, keyed by its path relative to the folder (forward slashes); empty when the folder does not exist
    static Map<String, Object> scan(Path folder) {
        Map<String, Object> queries = new TreeMap<>();
        if (!Files.isDirectory(folder)) {
            return queries;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(f -> Files.isRegularFile(f) && f.getFileName().toString().endsWith(".sql")).toList()) {
                String sql = Files.readString(file, StandardCharsets.UTF_8);
                if (sql.isBlank()) {
                    throw new IllegalStateException(file + " is empty.");
                }
                List<String> parameters = new ArrayList<>(NamedParameterSql.parameterNames(sql));
                queries.put(folder.relativize(file).toString().replace('\\', '/'), EndpointCatalog.ordered("parameters", parameters));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the SQL files under " + folder + ": " + e.getMessage(), e);
        }
        return queries;
    }
}
