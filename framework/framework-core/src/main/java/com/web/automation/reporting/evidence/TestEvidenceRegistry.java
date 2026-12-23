package com.web.automation.reporting.evidence;

import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.utils.logger.LoggerUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Calls every registered {@link TestEvidence}. Providers are discovered once; an exception from a provider is logged as a
 * warning and never reaches the caller, so collecting evidence cannot fail or alter a test.
 */
public final class TestEvidenceRegistry {

    private TestEvidenceRegistry() {
    }

    /** Lazy, thread-safe discovery on first use. */
    private static final class Providers {
        private static final List<TestEvidence> ALL = discover();

        private static List<TestEvidence> discover() {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            if (loader == null) {
                loader = TestEvidenceRegistry.class.getClassLoader();
            }
            List<TestEvidence> found = new ArrayList<>();
            for (TestEvidence evidence : ServiceLoader.load(TestEvidence.class, loader)) {
                found.add(evidence);
            }
            return List.copyOf(found);
        }
    }

    // Registered providers (empty when no test layer provides evidence, e.g. a pure API run)
    public static List<TestEvidence> providers() {
        return Providers.ALL;
    }

    // API calls of every provider, concatenated
    public static List<ApiModel> collectApiCalls() {
        List<ApiModel> calls = new ArrayList<>();
        each("collect API calls", provider -> calls.addAll(provider.collectApiCalls()));
        return calls;
    }

    // The first screenshot a provider captured
    public static Optional<String> captureScreenshot(String testName) {
        for (TestEvidence provider : providers()) {
            Optional<String> path = safely("capture a screenshot", provider, p -> p.captureScreenshot(testName));
            if (path != null && path.isPresent()) {
                return path;
            }
        }
        return Optional.empty();
    }

    // Console errors of every provider, concatenated
    public static List<String> collectConsoleErrors() {
        List<String> errors = new ArrayList<>();
        each("collect console errors", provider -> errors.addAll(provider.collectConsoleErrors()));
        return errors;
    }

    public static void afterTest() {
        each("release per-test evidence", TestEvidence::afterTest);
    }

    public static void onAbort() {
        each("release resources on abort", TestEvidence::onAbort);
    }

    public static void onSuiteFinish(Path reportDir) {
        each("write its suite artifacts", provider -> provider.onSuiteFinish(reportDir));
    }

    private static void each(String what, Consumer<TestEvidence> action) {
        for (TestEvidence provider : providers()) {
            safely(what, provider, p -> {
                action.accept(p);
                return null;
            });
        }
    }

    private static <T> T safely(String what, TestEvidence provider, Function<TestEvidence, T> call) {
        try {
            return call.apply(provider);
        } catch (RuntimeException e) {
            LoggerUtils.warn("[evidence] " + provider.getClass().getSimpleName() + " could not " + what + ": " + e.getMessage());
            return null;
        }
    }
}
