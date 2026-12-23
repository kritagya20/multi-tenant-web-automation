package com.web.automation.database.connection;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.database.query.QueryPolicy;
import com.web.automation.utils.logger.LoggerUtils;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * The single switch for database access and the place connections are borrowed.
 *
 * <p>Database access is on when the run's {@code databases.enabled} is {@code true}.
 * Connections are pooled per target; every borrowed connection must be closed by the caller.</p>
 */
public final class DBManager {

    private DBManager() {
    }

    // True when the run bound to the calling thread may query its databases; false when no run is bound
    public static boolean isEnabled() {
        RunContext run = RunContextHolder.currentOrNull();
        return run != null && isEnabled(run.config());
    }

    // Same as isEnabled(); kept for existing callers
    public static boolean isDbExecutionEnabled() {
        return isEnabled();
    }

    // databases.enabled of a layered configuration; false when the run configures no database at all
    public static boolean isEnabled(Config config) {
        if (config.databaseNames().isEmpty()) {
            return false;
        }
        String value = config.require("databases.enabled").trim();
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            throw new ConfigException("databases.enabled for " + config.description() + " must be true or false but is '" + value + "'.");
        }
        return Boolean.parseBoolean(value);
    }

    // Borrows a connection to the target; the caller must close it. Fails when database access is switched off.
    public static Connection borrow(DbTarget target) {
        if (!isEnabled()) {
            throw new IllegalStateException("Database access is switched off for this run (databases.enabled), "
                    + "but a query against " + target.description() + " was attempted.");
        }
        try {
            return DataSourceRegistry.borrow(target, QueryPolicy.current().pool());
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot connect to " + target.description() + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot open the connection pool for " + target.description() + ": " + e.getMessage(), e);
        }
    }

    // Opens and validates a connection to the default database; throws with the reason when it is unreachable
    public static void ensureAvailable() {
        DbTarget target = DbTargetResolver.resolve();
        try (Connection connection = borrow(target)) {
            if (!connection.isValid(5)) {
                throw new IllegalStateException("The connection to " + target.description() + " is not valid.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot validate the connection to " + target.description() + ": " + e.getMessage(), e);
        }
    }

    // True when database access is on and the default database answers; never throws
    public static boolean isDbConnected() {
        if (!isEnabled()) {
            return false;
        }
        try {
            ensureAvailable();
            return true;
        } catch (RuntimeException e) {
            LoggerUtils.warn("[DB] default database is not reachable: " + e.getMessage());
            return false;
        }
    }

    /**
     * Connections are now returned to the pool after every query, so there is nothing to close per test.
     *
     * @deprecated no effect; pools are closed at the end of the suite
     */
    @Deprecated
    public static void close() {
        // intentionally empty
    }

    // Closes every pool (end of suite)
    public static void shutdown() {
        DataSourceRegistry.closeAll();
    }
}
