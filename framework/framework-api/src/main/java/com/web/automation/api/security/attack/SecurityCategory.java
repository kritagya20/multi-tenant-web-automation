package com.web.automation.api.security.attack;

/** Kinds of attack payloads the security checks send. */
public enum SecurityCategory {
    SQL_INJECTION,
    XSS,
    COMMAND_INJECTION,
    LDAP_INJECTION,
    PATH_TRAVERSAL
}