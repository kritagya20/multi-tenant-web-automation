package com.web.automation.droplink_web.constants;

/** The screens on which a connection, or the try to get one, ends: what they say is how a person learns the reason. */
public enum EndScreen {

    /** One screen for an unknown, a used and a cancelled invitation, so guessing codes teaches nobody anything. */
    INVITATION_DEAD("That invitation does not work", "It may be mistyped, already used, or older than 10 minutes. Ask them for a new one."),
    SOMEONE_ELSE_ASKS("Someone else is at the door", "Another device is waiting to be let in there. Check with them, then try again in a minute."),
    TURNED_AWAY("They did not let you in", "Maybe the number did not match. Check with them, then try again."),
    INVITATION_CLOSED("Invitation closed", "You turned three people away, so we closed it in case someone was guessing. Start over to get a new one."),
    SOMEONE_IN_BETWEEN("Stop: someone may be in between", "The other device could not prove that it has your link, so we cut the connection. No file was sent. Start over with a new link, and send it another way this time.");

    private final String title;
    private final String text;

    EndScreen(String title, String text) {
        this.title = title;
        this.text = text;
    }

    public String title() {
        return title;
    }

    public String text() {
        return text;
    }
}
