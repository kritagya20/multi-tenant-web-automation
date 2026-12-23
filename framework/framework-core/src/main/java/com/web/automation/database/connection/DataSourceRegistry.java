package com.web.automation.database.connection;

import com.web.automation.core.config.LogMasking;
import com.web.automation.utils.logger.LoggerUtils;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import javax.sql.DataSource;

/**
 * One connection pool per database target, shared by every thread of the JVM.
 *
 * <p>Two targets with the same URL, user, password and session settings share a pool. Each pool opens read-only
 * connections (see the dialect), applies the target's session settings once per physical connection, and keeps no idle
 * connections alive on the shared database. Callers borrow a connection per query, roll it back and close it to return it.
 * All pools are closed at the end of the suite ({@link #closeAll()}) and, as a fallback, when the JVM exits.</p>
 */
public final class DataSourceRegistry {

    /** Pool-wide limits that are not per target. */
    public record PoolSettings(int defaultMaxSize, long connectionTimeoutMs) {

        public PoolSettings {
            if (defaultMaxSize < 1) {
                throw new IllegalArgumentException("defaultMaxSize must be at least 1");
            }
            if (connectionTimeoutMs < 250) {
                throw new IllegalArgumentException("connectionTimeoutMs must be at least 250");
            }
        }
    }

    private static final long IDLE_TIMEOUT_MS = 60_000;
    private static final long MAX_LIFETIME_MS = 600_000;

    private static final ConcurrentHashMap<String, DataSource> POOLS = new ConcurrentHashMap<>();
    private static final AtomicBoolean SHUTDOWN_HOOK = new AtomicBoolean(false);
    private static volatile Function<HikariConfig, DataSource> factory = HikariDataSource::new;

    private DataSourceRegistry() {
    }

    // Borrows a connection to the target; close it to give it back to the pool
    public static Connection borrow(DbTarget target, PoolSettings settings) throws SQLException {
        return dataSource(target, settings).getConnection();
    }

    // The pool of the target, created on first use
    static DataSource dataSource(DbTarget target, PoolSettings settings) {
        registerShutdownHookOnce();
        return POOLS.computeIfAbsent(poolKey(target), key -> create(target, settings, key));
    }

    // Number of open pools (for diagnostics and tests)
    public static int poolCount() {
        return POOLS.size();
    }

    // Closes every pool; the next query opens a new one
    public static void closeAll() {
        List<String> keys = new ArrayList<>(POOLS.keySet());
        for (String key : keys) {
            DataSource pool = POOLS.remove(key);
            if (pool instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                    LoggerUtils.debugger("[DB] pool " + poolName(key) + " closed");
                } catch (Exception e) {
                    LoggerUtils.warn("[DB] could not close pool " + maskLast4(poolName(key)) + ": " + e.getMessage());
                }
            }
        }
    }

    // Test hook: replaces how pools are built (for example to avoid a real database). Pass null to restore Hikari.
    static void useFactory(Function<HikariConfig, DataSource> newFactory) {
        closeAll();
        factory = newFactory == null ? HikariDataSource::new : newFactory;
    }

    private static DataSource create(DbTarget target, PoolSettings settings, String key) {
        HikariConfig config = new HikariConfig();
        config.setPoolName(poolName(key));
        config.setJdbcUrl(target.getUrl());
        config.setUsername(target.getUsername());
        config.setPassword(target.getPassword());
        config.setReadOnly(true);
        // Off, so the driver opens every transaction with BEGIN READ ONLY. With auto-commit on, read-only is only a session
        // default, and a plain "SELECT set_config('default_transaction_read_only', 'off', false)" would switch it off.
        config.setAutoCommit(false);
        config.setMaximumPoolSize(target.poolMaxSize() > 0 ? target.poolMaxSize() : settings.defaultMaxSize());
        config.setMinimumIdle(0);
        config.setIdleTimeout(IDLE_TIMEOUT_MS);
        config.setMaxLifetime(MAX_LIFETIME_MS);
        config.setConnectionTimeout(settings.connectionTimeoutMs());
        config.setDataSourceProperties(target.dialect().connectionProperties());
        String initSql = target.dialect().sessionInitSql(target.sessionSettings());
        if (initSql != null) {
            config.setConnectionInitSql(initSql);
            // Commits the init SQL; without it the first query's rollback would also undo the session settings (the RLS tenant)
            config.setIsolateInternalQueries(true);
        }
        String shownPoolName = maskLast4(config.getPoolName());
        LoggerUtils.debugger("[DB] pool " + config.getPoolName() + " starting");
        DataSource pool = factory.apply(config);
        LoggerUtils.debugger("[DB] pool " + config.getPoolName() + " started");
        LoggerUtils.info("[DB] pool " + shownPoolName + " opened for " + target.description()
                + " (max " + config.getMaximumPoolSize() + " connections, read-only"
                + (target.sessionSettings().isEmpty() ? "" : ", session settings " + target.sessionSettings().keySet()) + ")");
        return pool;
    }

    // Pool name shown in logs: "taf-db-" plus the first 12 hex characters of the pool key
    private static String poolName(String key) {
        return "taf-db-" + key.substring(0, 12);
    }

    // The value with its last characters masked (LogMasking): "taf-db-086e99e9ff3f" -> "taf-db-086e99e9****"
    static String maskLast4(String value) {
        return LogMasking.mask(value);
    }

    // Stable key without secrets in clear text: hash of URL, user, password and sorted session settings
    static String poolKey(DbTarget target) {
        StringBuilder material = new StringBuilder()
                .append(target.getUrl()).append('\n')
                .append(target.getUsername()).append('\n')
                .append(target.getPassword()).append('\n');
        for (Map.Entry<String, String> setting : new TreeMap<>(target.sessionSettings()).entrySet()) {
            material.append(setting.getKey()).append('=').append(setting.getValue()).append('\n');
        }
        material.append(target.poolMaxSize());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(material.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static void registerShutdownHookOnce() {
        if (SHUTDOWN_HOOK.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(DataSourceRegistry::closeAll, "taf-db-pool-shutdown"));
        }
    }
}
