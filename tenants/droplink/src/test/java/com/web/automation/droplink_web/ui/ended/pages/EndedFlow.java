package com.web.automation.droplink_web.ui.ended.pages;

import com.web.automation.droplink_web.constants.EndScreen;
import com.web.automation.utils.Verify;

/** How a person learns that it is over, and why. */
public class EndedFlow {

    private final EndedActions actions;

    public EndedFlow() {
        this.actions = new EndedActions();
    }

    public void verifyEnded(EndScreen screen) {
        Verify.equals("Screen title", screen.title(), actions.awaitTitle(screen.title()));
        Verify.equals("Reason", screen.text(), actions.getReason());
        Verify.isFalse("A file was received", actions.isFileReceived());
    }
}
