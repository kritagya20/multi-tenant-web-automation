package com.web.automation.droplink_web.ui.invite.pages;

import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.helpers.QrPicture;
import com.web.automation.ui.browser.ClipboardRecorder;
import com.web.automation.ui.browser.ShareSheetRecorder;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.utils.Verify;

/** The screen on which the creator shares the invitation. */
public class InviteFlow {

    private static final String TITLE_WITH_FILE = "Now bring them here";
    private static final String TITLE_WITHOUT_FILE = "Bring them here";
    private static final String COPY = "Copy the link";
    private static final String COPIED = "Copied ✓";
    private static final int LIFE_SECONDS = 600;
    private static final int START_TOLERANCE_SECONDS = 15;
    private static final String CODE = "[0-9A-Z]{4}-[0-9A-Z]{4}";

    private final InviteActions actions;

    public InviteFlow() {
        this.actions = new InviteActions();
    }

    public void verifyInvitationWithFile(String fileName, String fileType) {
        verifyInvitation(TITLE_WITH_FILE);
        Verify.equals("File name", fileName, actions.getFileName());
        Verify.equals("File type and size", fileType, actions.getFileType());
    }

    public void verifyInvitationWithoutFile() {
        verifyInvitation(TITLE_WITHOUT_FILE);
        Verify.isFalse("A file card is shown", actions.isFileShown());
    }

    // Takes the invitation the way a person does, with the Copy button
    public InviteLink copyLink() {
        ClipboardRecorder.start();
        actions.clickCopyLink();
        return InviteLink.parse(ClipboardRecorder.awaitCopied());
    }

    public void verifyCodeBelongsTo(InviteLink link) {
        Verify.isTrue("The code on screen is the one in the link", link.shownCode().equals(actions.getCode()));
    }

    public void verifyCopyIsConfirmed(String advice) {
        ClipboardRecorder.start();
        actions.clickCopyLink();
        Verify.equals("Copy button right after copying", COPIED, actions.awaitCopyButton(COPIED));
        Verify.equals("Advice", advice, actions.awaitCopyResult(advice));
        Verify.equals("Copy button a moment later", COPY, actions.awaitCopyButton(COPY));
    }

    public void verifyRefusedCopyIsExplained(String advice) {
        ClipboardRecorder.refuse();
        actions.clickCopyLink();
        Verify.equals("Advice", advice, actions.awaitCopyResult(advice));
        Verify.equals("Copy button", COPY, actions.awaitCopyButton(COPY));
    }

    // Has to come before the invitation: the page offers sharing only where the browser can
    public void useDeviceThatCanShare() {
        ShareSheetRecorder.start();
    }

    public void verifySharePassesOn(InviteLink link) {
        actions.clickShare();
        Verify.isTrue("The shared address is the invitation", link.url().equals(ShareSheetRecorder.awaitSharedUrl()));
    }

    public void verifyQrCodeHolds(InviteLink link) {
        Verify.isTrue("The QR code holds the invitation", link.url().equals(QrPicture.read(actions.photographQrCode())));
    }

    public void verifyCountdownRuns() {
        int left = actions.getSecondsLeft();
        Verify.isTrue("A new invitation has about 10 minutes left, shown " + left + " s", left <= LIFE_SECONDS && left >= LIFE_SECONDS - START_TOLERANCE_SECONDS);
        Verify.isTrue("The time goes down", actions.awaitLessThan(left));
    }

    // Nobody asks to be let in, and the invitation is still the same one
    public void verifyStillWaiting(InviteLink link) {
        Verify.equals("Screen title", TITLE_WITHOUT_FILE, actions.awaitTitle(TITLE_WITHOUT_FILE));
        verifyCodeBelongsTo(link);
    }

    public void cancel() {
        actions.clickCancel();
    }

    private void verifyInvitation(String title) {
        Verify.equals("Screen title", title, actions.awaitTitle(title));
        Verify.isTrue("The invitation has a code to read aloud", actions.getCode().matches(CODE));
        Verify.isFalse("The invitation was made without a server", WebSocketRecorder.openedAddresses().isEmpty());
    }
}
