package com.web.automation.database.accessor;

import com.web.automation.database.connection.DbTarget;
import com.web.automation.database.query.QueryExecutor;
import com.web.automation.database.query.SqlLoader;
import com.web.automation.utils.logger.LoggerUtils;

import java.sql.Timestamp;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Typed reads of {@code .sql} files with named parameters. The one class tests and DatabaseServices use for queries.
 *
 * <p><b>Waiting:</b> methods that need a row ({@code getRow}, {@code getSingleValue}, {@code getObject}) wait for it within the
 * run's {@code framework.database.awaitRow} budget, because the row is usually written by the UI action just before.
 * Methods that return lists ({@code getRows}, {@code getObjects}) read once: an empty list is a valid answer and is returned at once.
 * Runs that still use the deprecated {@code platform} parameter keep the original retry behaviour for both.</p>
 */
public class DatabaseAccessor {

    // Map.of rejects null values; this marker carries a null parameter value through it
    private static final Object NULL_VALUE = new Object();

    private final DbTarget dbTarget;

    // Reads the thread's override target when set, else the run's default database
    public DatabaseAccessor() {
        this(null);
    }

    // Reads an explicit database
    public DatabaseAccessor(DbTarget dbTarget) {
        this.dbTarget = dbTarget;
    }

    // Value of the named column in the first row. A NULL value is returned as null; a missing row or column throws.
    public <T> T getSingleValue(String sqlFilePath, String paramName, Object paramValue, String responseColumnName, Class<T> type) {
        SqlLoader loader = loader(sqlFilePath, Map.of(paramName, nullSafe(paramValue)));
        Map<String, Object> row = firstRow(loader, describe(paramName, paramValue));
        requireColumn(row, responseColumnName, sqlFilePath);
        T value = castValue(row.get(responseColumnName), type, responseColumnName);
        LoggerUtils.debugger(String.format("%s.%s = %s (%s=%s)", sqlFilePath, responseColumnName, value, paramName, paramValue));
        return value;
    }

    // Value of the named column in the first row; a missing row, a missing column or a NULL value throws
    public <T> T getSingleValue(String sqlFilePath, Map<String, Object> params, String responseColumnName, Class<T> type) {
        SqlLoader loader = loader(sqlFilePath, params);
        Map<String, Object> row = firstRow(loader, "params " + params);
        requireColumn(row, responseColumnName, sqlFilePath);
        Object raw = row.get(responseColumnName);
        if (raw == null) {
            throw fail(String.format("Column '%s' is NULL in SQL '%s' with params %s", responseColumnName, sqlFilePath, params));
        }
        T value = castValue(raw, type, responseColumnName);
        LoggerUtils.debugger(String.format("%s.%s = %s (params=%s)", sqlFilePath, responseColumnName, value, params));
        return value;
    }

    // Value of the first column in the first row. A NULL value is returned as null; a missing row throws.
    public <T> T getSingleValue(String sqlFilePath, String paramName, Object paramValue, Class<T> type) {
        SqlLoader loader = loader(sqlFilePath, Map.of(paramName, nullSafe(paramValue)));
        Map<String, Object> row = firstRow(loader, describe(paramName, paramValue));
        if (row.isEmpty()) {
            throw fail(String.format("No columns returned from SQL '%s'", sqlFilePath));
        }
        Map.Entry<String, Object> first = row.entrySet().iterator().next();
        T value = castValue(first.getValue(), type, first.getKey());
        LoggerUtils.debugger(String.format("%s.%s = %s (%s=%s)", sqlFilePath, first.getKey(), value, paramName, paramValue));
        return value;
    }

    // First row for one parameter; waits for it and throws when it never appears
    public Map<String, Object> getRow(String sqlFilePath, String paramName, Object paramValue) {
        Map<String, Object> row = firstRow(loader(sqlFilePath, Map.of(paramName, nullSafe(paramValue))), describe(paramName, paramValue));
        LoggerUtils.debugger(String.format("%s returned row (%s=%s)", sqlFilePath, paramName, paramValue));
        return row;
    }

    // First row for several parameters; waits for it and throws when it never appears
    public Map<String, Object> getRow(String sqlFilePath, Map<String, Object> params) {
        Map<String, Object> row = firstRow(loader(sqlFilePath, params), "params " + params);
        LoggerUtils.debugger(String.format("%s returned row (params=%s)", sqlFilePath, params));
        return row;
    }

    // All rows for one parameter; may be empty
    public List<Map<String, Object>> getRows(String sqlFilePath, String paramName, Object paramValue) {
        List<Map<String, Object>> rows = rows(loader(sqlFilePath, Map.of(paramName, nullSafe(paramValue))));
        LoggerUtils.debugger(String.format("%s returned %d rows (%s=%s)", sqlFilePath, rows.size(), paramName, paramValue));
        return rows;
    }

    // All rows for several parameters; may be empty
    public List<Map<String, Object>> getRows(String sqlFilePath, Map<String, Object> params) {
        List<Map<String, Object>> rows = rows(loader(sqlFilePath, params));
        LoggerUtils.debugger(String.format("%s returned %d rows (params=%s)", sqlFilePath, rows.size(), params));
        return rows;
    }

    // First row mapped to a domain object; waits for it and throws when it never appears
    public <T> T getObject(String sqlFilePath, String paramName, Object paramValue, RowMapper<T> mapper) {
        return mapper.map(getRow(sqlFilePath, paramName, paramValue));
    }

    // All rows mapped to domain objects; may be empty
    public <T> List<T> getObjects(String sqlFilePath, String paramName, Object paramValue, RowMapper<T> mapper) {
        return getRows(sqlFilePath, paramName, paramValue).stream().map(mapper::map).collect(Collectors.toList());
    }

    // Loads the file and binds every parameter as text (null binds SQL NULL)
    private static SqlLoader loader(String sqlFilePath, Map<String, ?> params) {
        if (params == null) {
            throw new IllegalArgumentException("params must not be null for SQL '" + sqlFilePath + "'; pass an empty map");
        }
        SqlLoader loader = SqlLoader.load(sqlFilePath);
        params.forEach((key, value) -> loader.bind(key, value == null || value == NULL_VALUE ? null : value.toString()));
        return loader;
    }

    // One read of the configured target (or the thread override / run default)
    private List<Map<String, Object>> rows(SqlLoader loader) {
        return dbTarget != null ? QueryExecutor.executeQuery(loader, dbTarget) : QueryExecutor.executeQueryResolved(loader);
    }

    // First row, waiting for it within the run's await budget
    private Map<String, Object> firstRow(SqlLoader loader, String what) {
        List<Map<String, Object>> rows = QueryExecutor.awaitRows(loader, dbTarget);
        if (rows.isEmpty()) {
            throw fail(String.format("No data found for SQL '%s' with %s", loader.origin(), what));
        }
        return rows.get(0);
    }

    private static void requireColumn(Map<String, Object> row, String column, String sqlFilePath) {
        if (!row.containsKey(column)) {
            throw fail(String.format("Column '%s' is not returned by SQL '%s'. Returned columns: %s", column, sqlFilePath, row.keySet()));
        }
    }

    private static RuntimeException fail(String message) {
        LoggerUtils.error(message);
        return new RuntimeException(message);
    }

    private static String describe(String paramName, Object paramValue) {
        return paramName + "='" + paramValue + "'";
    }

    private static Object nullSafe(Object value) {
        return value == null ? NULL_VALUE : value;
    }
    // Performs type-safe casting with conversion support
    @SuppressWarnings("unchecked")
    private <T> T castValue(Object value, Class<T> targetType, String columnName) {

        if (value == null) { return null; }

        try {

            if (targetType.isInstance(value)) {
                return targetType.cast(value);
            }

            if (targetType == String.class) {
                return (T) value.toString();
            }

            if (targetType == Integer.class || targetType == int.class) {

                if (value instanceof Number) {
                    return (T) Integer.valueOf(((Number) value).intValue());
                }

                return (T) Integer.valueOf(value.toString());
            }

            if (targetType == Long.class || targetType == long.class) {

                if (value instanceof Number) {
                    return (T) Long.valueOf(((Number) value).longValue());
                }

                return (T) Long.valueOf(value.toString());
            }

            if (targetType == Double.class || targetType == double.class) {

                if (value instanceof Number) {
                    return (T) Double.valueOf(((Number) value).doubleValue());
                }

                return (T) Double.valueOf(value.toString());
            }

            if (targetType == Boolean.class || targetType == boolean.class) {

                if (value instanceof Boolean) {
                    return (T) value;
                }

                if (value instanceof Number) {
                    return (T) Boolean.valueOf(((Number) value).intValue() != 0);
                }

                return (T) Boolean.valueOf(value.toString());
            }

            if (targetType == Timestamp.class) {

                if (value instanceof Timestamp) {
                    return (T) value;
                }

                if (value instanceof Date) {
                    return (T) new Timestamp(
                            ((Date) value).getTime()
                    );
                }
            }

            return targetType.cast(value);

        } catch (Exception e) {

            throw new RuntimeException(
                    String.format(
                            "Failed to cast column '%s' value '%s' (type: %s) to %s",
                            columnName,
                            value,
                            value.getClass().getName(),
                            targetType.getName()
                    ),
                    e
            );
        }
    }

    // Functional interface for mapping database rows to domain objects
    @FunctionalInterface
    public interface RowMapper<T> {
        T map(Map<String, Object> row);
    }
}