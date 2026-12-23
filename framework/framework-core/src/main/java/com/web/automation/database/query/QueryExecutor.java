package com.web.automation.database.query;

import com.web.automation.database.connection.DBManager;
import com.web.automation.database.connection.DbTarget;
import com.web.automation.database.connection.DbTargetResolver;
import com.web.automation.database.guard.ReadOnlyGuard;
import com.web.automation.utils.logger.LoggerUtils;
import com.web.automation.utils.wait.Pause;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Runs read-only SQL and returns the rows as {@code List<Map<column, value>>} (columns in select order).
 *
 * <p>Every query is checked by {@link ReadOnlyGuard}, runs on a pooled read-only connection and is bound with a
 * {@link PreparedStatement} when it comes from a {@link SqlLoader}. Raw SQL strings run as plain statements.
 * Each query has its own read-only transaction that is always rolled back, so a query can neither write nor leave a changed
 * session setting on the pooled connection for the next caller.</p>
 *
 * <p>Retries are explicit. Reads against the run's <b>default</b> database follow {@link QueryPolicy#current()}: tenant/app
 * runs read once; runs that use the deprecated {@code platform} parameter keep the original "retry an empty result" behaviour.
 * Reads against an explicit {@link DbTarget} never retry. To wait for a row that appears later, use
 * {@link #awaitRows(SqlLoader, DbTarget)} or {@code DatabaseAccessor.getRow}.</p>
 */
public final class QueryExecutor {

    private QueryExecutor() {
    }

    // Raw SQL against the default database (current-run retry policy)
    public static List<Map<String, Object>> executeQuery(String query) {
        QueryPolicy policy = QueryPolicy.current();
        return withEmptyRetry(policy.readAttempts(), policy, () -> runRaw(query, DbTargetResolver.resolve(), policy));
    }

    // Raw SQL against an explicit target; runs once
    public static List<Map<String, Object>> executeQuery(String query, DbTarget target) {
        return runRaw(query, target, QueryPolicy.current());
    }

    // Bound SQL against the default database (current-run retry policy)
    public static List<Map<String, Object>> executeQuery(SqlLoader loader) {
        QueryPolicy policy = QueryPolicy.current();
        return withEmptyRetry(policy.readAttempts(), policy, () -> runBound(loader, DbTargetResolver.resolve(), policy));
    }

    // Bound SQL against an explicit target; runs once
    public static List<Map<String, Object>> executeQuery(SqlLoader loader, DbTarget target) {
        return runBound(loader, target, QueryPolicy.current());
    }

    // Raw SQL against the thread's override when one is set (once), else the default database (current-run policy)
    public static List<Map<String, Object>> executeQueryResolved(String query) {
        return DbTargetResolver.hasOverride() ? executeQuery(query, DbTargetResolver.resolve()) : executeQuery(query);
    }

    // Bound SQL against the thread's override when one is set (once), else the default database (current-run policy)
    public static List<Map<String, Object>> executeQueryResolved(SqlLoader loader) {
        return DbTargetResolver.hasOverride() ? executeQuery(loader, DbTargetResolver.resolve()) : executeQuery(loader);
    }

    /**
     * Waits for at least one row: re-runs the query while the result is empty, within the run's await budget
     * ({@code framework.database.awaitRow.*}). Returns the last (possibly empty) result when the budget runs out.
     *
     * @param target the database, or null for the thread's override / the run's default database
     */
    public static List<Map<String, Object>> awaitRows(SqlLoader loader, DbTarget target) {
        QueryPolicy policy = QueryPolicy.current();
        DbTarget resolved = target != null ? target : DbTargetResolver.resolve();
        return withEmptyRetry(policy.awaitAttempts(), policy, () -> runBound(loader, resolved, policy));
    }

    private static List<Map<String, Object>> withEmptyRetry(int attempts, QueryPolicy policy, Supplier<List<Map<String, Object>>> query) {
        List<Map<String, Object>> rows = query.get();
        for (int attempt = 2; attempt <= attempts && rows.isEmpty(); attempt++) {
            LoggerUtils.debugger("[DB] empty result, retrying (" + attempt + "/" + attempts + ") in " + policy.intervalMs() + " ms");
            Pause.millis(policy.intervalMs());
            rows = query.get();
        }
        return rows;
    }

    private static List<Map<String, Object>> runRaw(String sql, DbTarget target, QueryPolicy policy) {
        ReadOnlyGuard.check(sql, "query against " + target.description());
        try (Connection connection = DBManager.borrow(target)) {
            return readAndRollBack(connection, () -> {
                try (Statement statement = connection.createStatement()) {
                    statement.setQueryTimeout(policy.queryTimeoutSec());
                    try (ResultSet rs = statement.executeQuery(sql)) {
                        return readRows(rs);
                    }
                }
            });
        } catch (SQLException e) {
            throw failure(target, sql, e);
        }
    }

    private static List<Map<String, Object>> runBound(SqlLoader loader, DbTarget target, QueryPolicy policy) {
        NamedParameterSql.Statement bound = loader.toStatement();
        ReadOnlyGuard.check(bound.sql(), loader.origin() + " against " + target.description());
        LoggerUtils.debugger("[DB] " + loader.origin() + " -> " + loader.build().replaceAll("\\s+", " ").trim());
        try (Connection connection = DBManager.borrow(target)) {
            return readAndRollBack(connection, () -> {
                try (PreparedStatement statement = connection.prepareStatement(bound.sql())) {
                    statement.setQueryTimeout(policy.queryTimeoutSec());
                    List<String> values = bound.values();
                    for (int i = 0; i < values.size(); i++) {
                        if (values.get(i) == null) {
                            statement.setNull(i + 1, Types.VARCHAR);
                        } else {
                            statement.setString(i + 1, values.get(i));
                        }
                    }
                    try (ResultSet rs = statement.executeQuery()) {
                        return readRows(rs);
                    }
                }
            });
        } catch (SQLException e) {
            throw failure(target, loader.origin() + ": " + loader.build(), e);
        }
    }

    /** A read that uses the borrowed connection. */
    interface Read<T> {
        T run() throws SQLException;
    }

    // Runs the read and always rolls its transaction back; a rollback failure never hides the error of the read itself
    static <T> T readAndRollBack(Connection connection, Read<T> read) throws SQLException {
        T result;
        try {
            result = read.run();
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                e.addSuppressed(rollbackFailure);
            }
            throw e;
        }
        connection.rollback();
        return result;
    }

    private static List<Map<String, Object>> readRows(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int columns = meta.getColumnCount();
        List<Map<String, Object>> rows = new ArrayList<>();
        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columns; i++) {
                row.put(meta.getColumnLabel(i), rs.getObject(i));
            }
            rows.add(row);
        }
        return rows;
    }

    private static RuntimeException failure(DbTarget target, String what, SQLException e) {
        return new RuntimeException("Query execution failed against " + target.description() + " (SQLState " + e.getSQLState() + "): "
                + e.getMessage() + "\nQuery: " + what, e);
    }
}
