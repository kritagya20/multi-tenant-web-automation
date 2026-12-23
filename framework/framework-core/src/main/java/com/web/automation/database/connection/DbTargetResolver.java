package com.web.automation.database.connection;

import com.web.automation.database.Databases;
import com.web.automation.utils.logger.LoggerUtils;

/**
 * Decides which database the default (target-less) queries of the current thread use: a per-thread override when a
 * test set one, otherwise the run's default database ({@link Databases#defaultTarget()}).
 */
public final class DbTargetResolver {

    private static final ThreadLocal<DbTarget> OVERRIDE = new ThreadLocal<>();

    private DbTargetResolver() {
    }

    // Redirects every default query of this thread to the target until clearOverride()
    public static void setOverride(DbTarget target) {
        OVERRIDE.set(target);
        LoggerUtils.info("[DbTargetResolver] Override set: " + target.description());
    }

    // Removes the override; the framework does this after every test method so it never leaks into the next test
    public static void clearOverride() {
        OVERRIDE.remove();
    }

    // The override when set, else the run's default database
    public static DbTarget resolve() {
        DbTarget override = OVERRIDE.get();
        return override != null ? override : Databases.defaultTarget();
    }

    // True when this thread has an override
    public static boolean hasOverride() {
        return OVERRIDE.get() != null;
    }
}
