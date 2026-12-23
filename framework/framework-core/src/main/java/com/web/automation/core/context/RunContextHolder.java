package com.web.automation.core.context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the {@link RunContext} of the code that is running.
 *
 * <p>Each TestNG {@code <test>} block registers its context under the block's name. A thread then attaches to a
 * context (the framework's setup methods do this before every test method), so parallel blocks that target different
 * tenants or environments never see each other's values. A thread that has not attached uses the registered context when
 * all registered contexts target the same tenant, app, environment and mode, which keeps helper threads and report code
 * working in the common case. When the targets differ, an unattached thread is an error rather than a guess.</p>
 */
public final class RunContextHolder {

    private static final ConcurrentHashMap<String, RunContext> REGISTRY = new ConcurrentHashMap<>();
    private static final ThreadLocal<RunContext> CURRENT = new ThreadLocal<>();

    private RunContextHolder() {
    }

    // Registers the context of a <test> block and attaches the calling thread to it
    public static void bind(String testName, RunContext context) {
        Objects.requireNonNull(testName, "testName");
        Objects.requireNonNull(context, "context");
        REGISTRY.put(testName, context);
        CURRENT.set(context);
    }

    // True when a <test> block has a registered context (false when its @BeforeTest setup failed)
    public static boolean isRegistered(String testName) {
        return REGISTRY.containsKey(testName);
    }

    // Attaches the calling thread to the context registered for the <test> block
    public static void attach(String testName) {
        RunContext context = REGISTRY.get(testName);
        if (context == null) {
            throw new IllegalStateException("No run context is registered for test '" + testName + "'. Registered: " + REGISTRY.keySet()
                    + ". The framework setup (CoreSetup) must run in @BeforeTest.");
        }
        CURRENT.set(context);
    }

    // Attaches the calling thread to a specific context, for example a virtual user created with RunContext#forUser
    public static void attach(RunContext context) {
        CURRENT.set(Objects.requireNonNull(context, "context"));
    }

    // Detaches the calling thread; the registered contexts stay available to reports that run after the tests
    public static void detach() {
        CURRENT.remove();
    }

    // Forgets every registered context (start of a suite) and detaches the calling thread
    public static void reset() {
        REGISTRY.clear();
        CURRENT.remove();
    }

    // The context of the calling code, or an error explaining why none can be chosen
    public static RunContext current() {
        RunContext context = currentOrNull();
        if (context != null) {
            return context;
        }
        Collection<String> names = new ArrayList<>(REGISTRY.keySet());
        if (names.isEmpty()) {
            throw new IllegalStateException("No run context exists yet. Test classes must extend a framework setup class "
                    + "(for example BrowserSetup) so that tenant, app and env are bound before use.");
        }
        throw new IllegalStateException("This thread is not attached to a run context and " + names.size()
                + " are registered " + names + ". Call RunContextHolder.attach(testName) on threads you create yourself.");
    }

    // The context of the calling code, or null when it cannot be determined
    public static RunContext currentOrNull() {
        RunContext attached = CURRENT.get();
        return attached != null ? attached : sharedContextOrNull();
    }

    // For a thread that never attached: the registered context when there is only one, or when every registered
    // context targets the same tenant, app, environment and mode (a suite with many <test> blocks for one app).
    // Contexts of different targets are never guessed between.
    private static RunContext sharedContextOrNull() {
        RunContext first = null;
        for (RunContext candidate : REGISTRY.values()) {
            if (first == null) {
                first = candidate;
            } else if (!first.identity().equals(candidate.identity())) {
                return null;
            }
        }
        return first;
    }
}