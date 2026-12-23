package com.web.automation.database.query;

/** Facts about SQL text that ignore literals and comments: the first keyword and the number of statements. */
public final class SqlText {

    /**
     * @param firstKeyword   first word of executable code (after comments and opening parentheses), or "" when none
     * @param statementCount statements separated by top-level semicolons; a trailing semicolon does not add one
     */
    public record Shape(String firstKeyword, int statementCount) {
    }

    private SqlText() {
    }

    public static Shape shape(String sql) {
        StringBuilder keyword = new StringBuilder();
        boolean[] keywordDone = {false};
        int[] statements = {0};
        boolean[] codeSinceSemicolon = {false};
        SqlScanner.scan(sql, new SqlScanner.Visitor() {
            @Override
            public int code(String text, int index) {
                char c = text.charAt(index);
                if (c == ';') {
                    if (codeSinceSemicolon[0]) {
                        statements[0]++;
                    }
                    codeSinceSemicolon[0] = false;
                    return 1;
                }
                if (!Character.isWhitespace(c)) {
                    codeSinceSemicolon[0] = true;
                }
                if (!keywordDone[0]) {
                    if (Character.isLetter(c)) {
                        keyword.append(c);
                    } else if (keyword.length() > 0) {
                        keywordDone[0] = true;
                    } else if (!Character.isWhitespace(c) && c != '(') {
                        keywordDone[0] = true;
                    }
                }
                return 1;
            }

            @Override
            public void opaque(String text, int start, int end) {
                boolean comment = text.startsWith("--", start) || text.startsWith("/*", start);
                if (!comment) {
                    codeSinceSemicolon[0] = true;
                    if (keyword.length() > 0) {
                        keywordDone[0] = true;
                    } else if (!keywordDone[0]) {
                        keywordDone[0] = true;     // statement starts with a literal: no keyword
                    }
                } else if (keyword.length() > 0) {
                    keywordDone[0] = true;
                }
            }
        });
        if (codeSinceSemicolon[0]) {
            statements[0]++;
        }
        return new Shape(keyword.toString(), statements[0]);
    }
}
