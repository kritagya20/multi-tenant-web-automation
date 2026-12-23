package com.web.automation.ui.driver;

import com.web.automation.utils.logger.LoggerUtils;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** The open browsers: those of the calling thread's test for evidence, and all of them for closing on abort. */
public final class BrowserSessions {

    private static final ThreadLocal<List<BrowserSession>> OF_TEST = ThreadLocal.withInitial(CopyOnWriteArrayList::new);
    private static final Set<BrowserSession> OPEN = ConcurrentHashMap.newKeySet();

    private BrowserSessions() {
    }

    public static void add(BrowserSession session) {
        if (ofTest().stream().anyMatch(open -> open.name().equals(session.name()))) {
            session.quit();
            throw new IllegalArgumentException("A browser named '" + session.name() + "' is already open in this test.");
        }
        OF_TEST.get().add(session);
        OPEN.add(session);
    }

    // The browsers of the calling thread's test, in the order they were opened
    public static List<BrowserSession> ofTest() {
        return List.copyOf(OF_TEST.get());
    }

    // Closes every browser of the calling thread's test; one that fails to close does not keep the others open
    public static void quitOfTest() {
        try {
            ofTest().forEach(BrowserSessions::quit);
        } finally {
            OF_TEST.remove();
            DriverManager.setDriver(null);
        }
    }

    // Closes the browsers of every thread, when the JVM stops before the suite finished
    public static void quitAll() {
        OPEN.forEach(BrowserSessions::quit);
    }

    private static void quit(BrowserSession session) {
        try {
            session.quit();
        } catch (RuntimeException e) {
            LoggerUtils.warn("Browser '" + session.name() + "' did not close cleanly: " + e.getMessage());
        } finally {
            OPEN.remove(session);
        }
    }
}
