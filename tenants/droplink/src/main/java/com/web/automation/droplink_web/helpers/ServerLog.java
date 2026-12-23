package com.web.automation.droplink_web.helpers;

import com.web.automation.core.context.RunContextHolder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** The file a local server writes its log to ({@code droplink.serverLog}). */
public final class ServerLog {

    private final Path file;

    public ServerLog(Path file) {
        this.file = file;
    }

    // The log of the server of the run bound to the calling thread
    public static ServerLog forCurrentRun() {
        return new ServerLog(Path.of(RunContextHolder.current().config().require("droplink.serverLog")));
    }

    public int length() {
        return read().length();
    }

    // What was written after the log had this length
    public String since(int length) {
        return read().substring(length);
    }

    private String read() {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the server log " + file.toAbsolutePath()
                    + "; start the server as README.md of this module says", e);
        }
    }
}
