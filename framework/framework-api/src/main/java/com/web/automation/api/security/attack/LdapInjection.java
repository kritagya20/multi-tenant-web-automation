package com.web.automation.api.security.attack;

/** LDAP filter injection payloads. */
public enum LdapInjection implements SecurityAttack {

    WILDCARD("*"),
    OR_BYPASS("*)(uid=*))(|(uid=*"),
    ADMIN_BYPASS("admin*)(|(password=*)"),
    FILTER_BREAK("*)(&(objectClass=*))"),
    NULL_BYTE("admin%00");

    private final String payload;

    LdapInjection(String payload) {
        this.payload = payload;
    }

    @Override
    public String payload() {
        return payload;
    }

    @Override
    public SecurityCategory category() {
        return SecurityCategory.LDAP_INJECTION;
    }
}