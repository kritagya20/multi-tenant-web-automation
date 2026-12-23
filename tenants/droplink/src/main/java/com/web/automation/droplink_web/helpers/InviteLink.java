package com.web.automation.droplink_web.helpers;

import com.web.automation.core.context.RunContextHolder;
import com.web.automation.utils.TestDataFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An invitation link: everything after the # stays in the browser.
 *
 * @param code   names the room
 * @param secret proves to both devices that nobody is in between; it never reaches a server, a log or a report
 */
public record InviteLink(String code, String secret) {

    private static final int SECRET_LENGTH = 22;
    private static final Pattern AFTER_HASH = Pattern.compile("([0-9A-HJKMNP-TV-Z]{8})\\.([A-Za-z0-9_-]{" + SECRET_LENGTH + "})");

    // A well-formed link to a room that does not exist
    public static InviteLink toNoRoom(String code) {
        return new InviteLink(code, TestDataFactory.randomAlphanumeric(SECRET_LENGTH));
    }

    // The invitation in a link that the page made; the message of a failure leaves the link out, because it is private
    public static InviteLink parse(String url) {
        String start = siteUrl() + "#";
        Matcher parts = AFTER_HASH.matcher(url.startsWith(start) ? url.substring(start.length()) : "");
        if (!parts.matches()) {
            throw new AssertionError("The page made a link that is no invitation: expected " + start + "CODE.SECRET");
        }
        return new InviteLink(parts.group(1), parts.group(2));
    }

    // The same invitation as somebody would have it who knows the code but not the secret
    public InviteLink withWrongSecret() {
        char first = secret.charAt(0);
        return new InviteLink(code, (first == 'A' ? 'B' : 'A') + secret.substring(1));
    }

    // The code as the page shows it, for example ABCD-1234
    public String shownCode() {
        return code.substring(0, 4) + "-" + code.substring(4);
    }

    public String url() {
        return url(code + "." + secret);
    }

    // The address of the page with any text after the #, also one that is no invitation
    public static String url(String afterHash) {
        return siteUrl() + "#" + afterHash;
    }

    public static String siteUrl() {
        return RunContextHolder.current().config().require("ui.baseUrl");
    }

    // Leaves the secret out, so a link can be named in a log
    @Override
    public String toString() {
        return "invitation link " + code;
    }
}
