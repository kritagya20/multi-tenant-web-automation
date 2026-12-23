package com.web.automation.api.security.attack;

/** One attack payload, implemented by the attack enums of each category. */
public interface SecurityAttack {

    // The text placed into a field, query parameter or path segment
    String payload();

    SecurityCategory category();
}