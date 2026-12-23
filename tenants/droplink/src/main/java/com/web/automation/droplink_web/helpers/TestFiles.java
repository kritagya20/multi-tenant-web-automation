package com.web.automation.droplink_web.helpers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Files made for one test, in a folder of their own that is removed when it closes. */
public final class TestFiles implements AutoCloseable {

    private static final long SEED = 20261223L;

    private final Path folder;
    private final List<Path> files = new ArrayList<>();

    public TestFiles() {
        try {
            this.folder = Files.createTempDirectory("droplink-test-");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create a folder for test files", e);
        }
    }

    // A file of exactly this many bytes; the content looks random but is the same in every run
    public Path create(String name, int bytes) {
        byte[] content = new byte[bytes];
        new Random(SEED).nextBytes(content);
        try {
            Path file = Files.write(folder.resolve(name), content);
            files.add(file);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the test file " + name, e);
        }
    }

    @Override
    public void close() {
        try {
            for (Path file : files) {
                Files.deleteIfExists(file);
            }
            Files.deleteIfExists(folder);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot remove the test files in " + folder, e);
        }
    }
}
