package com.web.automation.core.export;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes export documents as UTF-8 JSON, atomically (a reader never sees half a file). */
public final class ExportFiles {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DefaultPrettyPrinter PRETTY = new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n"));

    private ExportFiles() {
    }

    /**
     * Writes the document to the file, creating folders. A sensitive file (one that holds secrets) is readable by its
     * owner only where the file system supports POSIX permissions; on Windows it inherits the folder's access rules.
     */
    public static void write(Path file, Object document, boolean sensitive) {
        try {
            Path folder = file.toAbsolutePath().getParent();
            Files.createDirectories(folder);
            Path temp = Files.createTempFile(folder, file.getFileName().toString(), ".tmp");
            if (sensitive && FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
            }
            Files.writeString(temp, JSON.writer(PRETTY).writeValueAsString(document) + "\n");
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file + ": " + e.getMessage(), e);
        }
    }

    /**
     * Parses {@code --name value} pairs; every name in {@code required} must be present with a non-blank value (there
     * are no defaults), and unknown names are rejected.
     */
    public static Map<String, String> arguments(String[] args, List<String> required, String usage) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String name = args[i];
            if (!name.startsWith("--") || i + 1 >= args.length) {
                throw new IllegalArgumentException("Expected --name value pairs but got '" + name + "'. Usage: " + usage);
            }
            String key = name.substring(2);
            if (!required.contains(key)) {
                throw new IllegalArgumentException("Unknown argument --" + key + ". Usage: " + usage);
            }
            values.put(key, args[++i]);
        }
        List<String> missing = required.stream().filter(key -> isUnset(values.get(key))).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Missing argument(s) " + missing + " (a Maven property not passed with -D arrives as '${...}'). Usage: " + usage);
        }
        return values;
    }

    // Blank, or holding a Maven placeholder anywhere: a path built from an unset property (.../queries/${export.app}) is unset too
    private static boolean isUnset(String value) {
        return value == null || value.isBlank() || value.contains("${");
    }
}
