package com.web.automation.api.security.attack;

/** Cross-site scripting payloads, raw and encoded. */
public enum XssAttack implements SecurityAttack {

    SCRIPT_TAG("<script>alert(1)</script>"),
    IMG_ONERROR("<img src=x onerror=alert(1)>"),
    SVG_ONLOAD("<svg onload=alert(1)>"),
    JAVASCRIPT_URI("javascript:alert(1)"),
    HTML_ENTITY("&lt;script&gt;alert(1)&lt;/script&gt;"),
    URL_ENCODED("%3Cscript%3Ealert(1)%3C/script%3E"),
    DOUBLE_URL_ENCODED("%253Cscript%253Ealert(1)%253C/script%253E"),
    UNICODE("\\u003Cscript\\u003Ealert(1)\\u003C/script\\u003E");

    private final String payload;

    XssAttack(String payload) {
        this.payload = payload;
    }

    @Override
    public String payload() {
        return payload;
    }

    @Override
    public SecurityCategory category() {
        return SecurityCategory.XSS;
    }
}