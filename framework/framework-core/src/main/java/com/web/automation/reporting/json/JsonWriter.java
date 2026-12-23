package com.web.automation.reporting.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.web.automation.reporting.json.models.RunModel;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.*;

/**
 * Writes periodic snapshots of the RunModel to disk. Environment metadata (env/platform/
 * browser/network/suite) is maintained solely by
 * ExtentReportListener.refreshEnvironmentMetadata() — this class must not also write to
 * RunModel.environment, or it will clobber those values with stale/wrong defaults on
 * every snapshot.
 */
public class JsonWriter {

    static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .disable(SerializationFeature.INDENT_OUTPUT);

    private final Path outputDir;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private volatile Path currentJsonPath;

    public JsonWriter(Path outputDir) {
        this.outputDir = outputDir;
        try { Files.createDirectories(outputDir); } catch (IOException ignored){}
    }

    public void startPeriodicFlush(long intervalSec) {
        scheduler.scheduleAtFixedRate(() -> {
            try { writeSnapshot(false); } catch (Exception e) { e.printStackTrace(); }
        }, intervalSec, intervalSec, TimeUnit.SECONDS);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { writeSnapshot(true); } catch (Exception ignored) {}
            scheduler.shutdownNow();
        }));
    }

    public synchronized void writeSnapshot(boolean finalFlush) throws IOException {
        RunModel run = RunAggregator.getInstance().getRunModel();

        if (finalFlush && !"COMPLETED".equalsIgnoreCase(run.status)) {
            RunAggregator.getInstance().markHalted();
            run = RunAggregator.getInstance().getRunModel();
        }

        String fileName = run.runId + ".json";
        Path tmp = outputDir.resolve(fileName + ".tmp");
        Path finalPath = outputDir.resolve(fileName);

        MAPPER.writeValue(tmp.toFile(), run);

        Files.move(tmp, finalPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        currentJsonPath = finalPath;
    }

    public Path getCurrentJsonPath() { return currentJsonPath; }

    public void stop() { scheduler.shutdownNow(); }
}
