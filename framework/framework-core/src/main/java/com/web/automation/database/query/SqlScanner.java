package com.web.automation.database.query;

/**
 * Walks SQL text and tells which characters are executable code and which belong to a string literal,
 * quoted identifier, dollar-quoted body or comment. Shared by the parameter binder and the read-only guard,
 * so both agree on what counts as SQL. Covers the PostgreSQL lexical rules the test queries use:
 * {@code '...'} with {@code ''} escapes, {@code E'...'} with backslash escapes, {@code "..."}, {@code $tag$...$tag$},
 * {@code -- line} and nested {@code /* block * /} comments.
 */
final class SqlScanner {

    /** Receives the SQL in order: code one character at a time, everything else as whole spans. */
    interface Visitor {

        // An executable character at the index; return how many characters were consumed (at least 1)
        int code(String sql, int index);

        // A literal, quoted identifier or comment, copied through unchanged
        void opaque(String sql, int start, int end);
    }

    private SqlScanner() {
    }

    // Visits the whole text; an unterminated literal or comment is treated as running to the end of the text
    static void scan(String sql, Visitor visitor) {
        int i = 0;
        int length = sql.length();
        while (i < length) {
            int end = opaqueEnd(sql, i);
            if (end > i) {
                visitor.opaque(sql, i, end);
                i = end;
            } else {
                i += Math.max(1, visitor.code(sql, i));
            }
        }
    }

    // End index of the literal or comment that starts at i, or i itself when code starts there
    private static int opaqueEnd(String sql, int i) {
        char c = sql.charAt(i);
        if (c == '\'') {
            boolean backslashEscapes = i > 0 && (sql.charAt(i - 1) == 'E' || sql.charAt(i - 1) == 'e')
                    && (i < 2 || !Character.isLetterOrDigit(sql.charAt(i - 2)));
            return quotedEnd(sql, i, '\'', backslashEscapes);
        }
        if (c == '"') {
            return quotedEnd(sql, i, '"', false);
        }
        if (c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
            int newline = sql.indexOf('\n', i);
            return newline < 0 ? sql.length() : newline;
        }
        if (c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
            return blockCommentEnd(sql, i);
        }
        if (c == '$') {
            return dollarQuoteEnd(sql, i);
        }
        return i;
    }

    private static int quotedEnd(String sql, int start, char quote, boolean backslashEscapes) {
        int i = start + 1;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (backslashEscapes && c == '\\') {
                i += 2;
            } else if (c == quote) {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                    i += 2;
                } else {
                    return i + 1;
                }
            } else {
                i++;
            }
        }
        return sql.length();
    }

    private static int blockCommentEnd(String sql, int start) {
        int depth = 0;
        int i = start;
        while (i < sql.length() - 1) {
            if (sql.charAt(i) == '/' && sql.charAt(i + 1) == '*') {
                depth++;
                i += 2;
            } else if (sql.charAt(i) == '*' && sql.charAt(i + 1) == '/') {
                depth--;
                i += 2;
                if (depth == 0) {
                    return i;
                }
            } else {
                i++;
            }
        }
        return sql.length();
    }

    // $$...$$ or $tag$...$tag$; "$1" (a positional parameter) is code, not a dollar quote
    private static int dollarQuoteEnd(String sql, int start) {
        int i = start + 1;
        if (i < sql.length() && (Character.isLetter(sql.charAt(i)) || sql.charAt(i) == '_')) {
            while (i < sql.length() && (Character.isLetterOrDigit(sql.charAt(i)) || sql.charAt(i) == '_')) {
                i++;
            }
        }
        if (i >= sql.length() || sql.charAt(i) != '$') {
            return start;
        }
        if (start > 0 && (Character.isLetterOrDigit(sql.charAt(start - 1)) || sql.charAt(start - 1) == '_')) {
            return start; // part of an identifier such as a$b
        }
        String tag = sql.substring(start, i + 1);
        int close = sql.indexOf(tag, i + 1);
        return close < 0 ? sql.length() : close + tag.length();
    }
}
