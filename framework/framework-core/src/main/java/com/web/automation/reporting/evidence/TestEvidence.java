package com.web.automation.reporting.evidence;

import com.web.automation.reporting.json.models.ApiModel;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Evidence about the running test that only a test layer can collect (for example the browser layer: screenshots and the
 * API calls the page made). The report listener asks every registered implementation, so the reporting code in
 * framework-core needs no browser or HTTP client of its own.
 *
 * <p>Implementations are registered through ServiceLoader (a META-INF/services entry named after this interface), keep
 * per-thread state only and must not throw: a failure to collect evidence never changes a test's result.</p>
 */
public interface TestEvidence {

    // API calls observed for the calling thread's test, in call order
    default List<ApiModel> collectApiCalls() {
        return List.of();
    }

    // Saves a screenshot for the failed test and returns its file path, or empty when there is nothing to capture
    default Optional<String> captureScreenshot(String testName) {
        return Optional.empty();
    }

    // Errors the page logged to its console during the failed test (uncaught exceptions, failed loads), oldest first
    default List<String> collectConsoleErrors() {
        return List.of();
    }

    // Releases the calling thread's per-test caches after a test finished
    default void afterTest() {
    }

    // The JVM is stopping before the suite finished: release external resources such as browsers
    default void onAbort() {
    }

    // The suite finished (or the JVM is stopping): write any extra artifact into the report folder, e.g. an API workbook
    default void onSuiteFinish(Path reportDir) {
    }
}
