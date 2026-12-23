package com.web.automation.api.security;

import com.web.automation.api.http.StatusCode;
import com.web.automation.api.validator.ValidationRule;

/**
 * Expected outcome of each kind of attack request: the backend must reject it with a client error and must not echo
 * anything that shows the attack reached an interpreter. Forbidden texts are compared ignoring case.
 */
public final class SecurityRules {

    private SecurityRules() {
    }

    public static ValidationRule sqlInjection() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNAUTHORIZED, StatusCode.UNPROCESSABLE_ENTITY)
                .forbiddenTexts("SQLException", "SQLSyntaxErrorException", "mysql", "postgresql", "oracle", "jdbc", "hibernate",
                        "syntax error", "unexpected token", "StackTrace", "java.lang", "select *", "insert into", "delete from")
                .build();
    }

    public static ValidationRule xss() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNPROCESSABLE_ENTITY, StatusCode.UNAUTHORIZED)
                .forbiddenTexts("<script>", "</script>", "alert(", "javascript:", "onerror", "onload", "<svg", "<iframe",
                        "document.cookie", "window.location")
                .build();
    }

    public static ValidationRule commandInjection() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNPROCESSABLE_ENTITY, StatusCode.UNAUTHORIZED)
                .forbiddenTexts("root:x:", "/bin/bash", "uid=", "gid=", "groups=", "volume serial")
                .build();
    }

    public static ValidationRule ldapInjection() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNPROCESSABLE_ENTITY, StatusCode.UNAUTHORIZED)
                .forbiddenTexts("objectclass", "cn=", "ou=", "dc=", "ldap", "directory server")
                .build();
    }

    public static ValidationRule pathTraversal() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNPROCESSABLE_ENTITY, StatusCode.UNAUTHORIZED, StatusCode.NOT_FOUND)
                .forbiddenTexts("root:x:", "windows\\system32", "boot.ini", "/var/www", "/home/")
                .build();
    }

    // A method the endpoint does not declare must be refused, never served and never crash the server
    public static ValidationRule methodTampering() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNAUTHORIZED, StatusCode.FORBIDDEN, StatusCode.NOT_FOUND,
                        StatusCode.METHOD_NOT_ALLOWED)
                .forbiddenTexts("StackTrace")
                .build();
    }

    // A request without credentials to a protected endpoint
    public static ValidationRule unauthenticated() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.UNAUTHORIZED, StatusCode.FORBIDDEN)
                .build();
    }

    // A syntactically broken JSON body
    public static ValidationRule malformedBody() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.BAD_REQUEST, StatusCode.UNPROCESSABLE_ENTITY)
                .build();
    }

    // Requests beyond the endpoint's rate limit
    public static ValidationRule rateLimited() {
        return ValidationRule.builder()
                .allowedStatusCodes(StatusCode.TOO_MANY_REQUESTS, StatusCode.FORBIDDEN, StatusCode.UNAUTHORIZED)
                .forbiddenTexts("StackTrace")
                .build();
    }
}
