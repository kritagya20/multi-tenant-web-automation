package com.web.automation.api.security.attack;

/** Directory traversal payloads, raw and encoded. */
public enum PathTraversal implements SecurityAttack {

    ETC_PASSWD("../../../../etc/passwd"),
    WINDOWS_HOSTS("..\\..\\..\\Windows\\System32\\drivers\\etc\\hosts"),
    WEB_CONFIG("../../../../web.config"),
    DOT_DOT("../"),
    URL_ENCODED("%2e%2e%2f"),
    DOUBLE_URL_ENCODED("%252e%252e%252f");

    private final String payload;

    PathTraversal(String payload) {
        this.payload = payload;
    }

    @Override
    public String payload() {
        return payload;
    }

    @Override
    public SecurityCategory category() {
        return SecurityCategory.PATH_TRAVERSAL;
    }
}