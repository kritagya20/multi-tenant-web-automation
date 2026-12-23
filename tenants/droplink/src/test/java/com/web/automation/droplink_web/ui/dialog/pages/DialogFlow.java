package com.web.automation.droplink_web.ui.dialog.pages;

import com.web.automation.utils.Verify;

/** Opening and closing one of the page's dialogs. */
public class DialogFlow {

    private final DialogActions actions;

    // The name is the first part of the dialog's test ids
    public DialogFlow(String name) {
        this.actions = new DialogActions(name);
    }

    public void verifyOpen(String title) {
        Verify.isTrue("The dialog is open", actions.awaitOpen(true));
        Verify.equals("Title of the dialog", title, actions.awaitTitle(title));
    }

    public void close() {
        actions.clickClose();
        verifyClosed("the close button");
    }

    // With the button, the keyboard, and a click beside it
    public void verifyClosesEveryWay(String title, Runnable open) {
        open.run();
        verifyOpen(title);
        close();

        open.run();
        verifyOpen(title);
        actions.pressEscape();
        verifyClosed("Escape");

        open.run();
        verifyOpen(title);
        actions.clickOutside();
        verifyClosed("a click outside");
    }

    private void verifyClosed(String how) {
        Verify.isTrue("The dialog is closed by " + how, actions.awaitOpen(false));
    }
}
