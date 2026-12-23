package com.web.automation.database.guard;

import com.web.automation.database.query.SqlText;

import java.util.Locale;
import java.util.Set;

/**
 * First line of the read-only policy: only a single read statement may be sent. The second line is the transaction: every
 * query runs inside BEGIN READ ONLY and is rolled back, so a data-modifying CTE that passes this check is still refused by the
 * server. The third line is outside this code: the database user should hold SELECT rights only.
 */
public final class ReadOnlyGuard {

    private static final Set<String> READ_KEYWORDS = Set.of("select", "with", "values", "show", "explain", "table");

    private ReadOnlyGuard() {
    }

    // Throws when the SQL is empty, is not a read, or contains more than one statement
    public static void check(String sql, String origin) {
        SqlText.Shape shape = SqlText.shape(sql);
        if (shape.firstKeyword().isEmpty()) {
            throw new ReadOnlyViolationException("Refusing to run " + origin + ": the SQL is empty.");
        }
        String keyword = shape.firstKeyword().toLowerCase(Locale.ROOT);
        if (!READ_KEYWORDS.contains(keyword)) {
            throw new ReadOnlyViolationException("Refusing to run " + origin + ": database access is read-only, but the statement starts with '"
                    + keyword.toUpperCase(Locale.ROOT) + "'. Allowed: SELECT, WITH, VALUES, SHOW, EXPLAIN, TABLE.");
        }
        if (shape.statementCount() > 1) {
            throw new ReadOnlyViolationException("Refusing to run " + origin + ": it contains " + shape.statementCount()
                    + " statements. Send one statement per query.");
        }
    }
}
