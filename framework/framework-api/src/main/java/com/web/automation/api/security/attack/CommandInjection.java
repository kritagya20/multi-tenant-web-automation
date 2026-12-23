package com.web.automation.api.security.attack;

/** Operating-system command injection payloads (Unix and Windows). */
public enum CommandInjection implements SecurityAttack {

    SEMICOLON_LS("; ls"),
    SEMICOLON_CAT_PASSWD("; cat /etc/passwd"),
    AND_WHOAMI("&& whoami"),
    PIPE_ID("| id"),
    BACKTICK_WHOAMI("`whoami`"),
    SUBSHELL("$(whoami)"),
    WINDOWS_DIR("& dir"),
    WINDOWS_IPCONFIG("& ipconfig");

    private final String payload;

    CommandInjection(String payload) {
        this.payload = payload;
    }

    @Override
    public String payload() {
        return payload;
    }

    @Override
    public SecurityCategory category() {
        return SecurityCategory.COMMAND_INJECTION;
    }
}