package com.web.automation.droplink_web.ui.line.pages;

import com.web.automation.droplink_web.ui.dialog.pages.DialogFlow;
import com.web.automation.utils.Verify;

/** The line between two connected devices, seen on one of them. */
public class LineFlow {

    private static final String TITLE = "You are connected";
    private static final String CHECKED = "Only you two on this line";
    private static final String NOT_CHECKED = "Line not checked";
    private static final String PICTURE_CONNECTED = "connected";
    private static final String WARNING = "This connection used a typed code, so we could not check the line. For private files, connect with the link or QR code instead.";

    private final LineActions actions;

    public LineFlow() {
        this.actions = new LineActions();
    }

    public void verifyConnected() {
        Verify.equals("Screen title", TITLE, actions.awaitTitle(TITLE));
        Verify.isTrue("The picture shows a connected line", actions.isPictureIn(PICTURE_CONNECTED));
    }

    // The devices proved to each other that nobody is in between
    public void verifyChecked() {
        Verify.equals("Line", CHECKED, actions.awaitLineStatus(CHECKED));
        Verify.equals("Warning about the line", "", actions.getWarning());
    }

    public void verifyNotChecked() {
        Verify.equals("Line", NOT_CHECKED, actions.awaitLineStatus(NOT_CHECKED));
        Verify.equals("Warning about the line", WARNING, actions.getWarning());
    }

    public void verifyExplanationOpensAndCloses() {
        new DialogFlow("line").verifyClosesEveryWay(CHECKED, actions::clickLineStatus);
    }
}
