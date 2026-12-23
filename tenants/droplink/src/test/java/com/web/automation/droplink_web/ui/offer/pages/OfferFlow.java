package com.web.automation.droplink_web.ui.offer.pages;

import com.web.automation.utils.Verify;

import java.nio.file.Path;

/** Offering one file to the other device, and answering such an offer. */
public class OfferFlow {

    private static final String OFFERED_TITLE = "They have a file for you";
    private static final String RECEIVED_TITLE = "It is here";
    private static final String DELIVERED_TITLE = "Delivered";
    private static final String TURNED_DOWN = " was turned down.";

    private final OfferActions actions;

    public OfferFlow() {
        this.actions = new OfferActions();
    }

    public void offer(Path file) {
        actions.chooseFile(file);
        Verify.isTrue("The same file can be chosen again", actions.isFileInputEmpty());
    }

    public void verifyOffered(String fileName) {
        Verify.equals("Screen title", OFFERED_TITLE, actions.awaitTitle(OFFERED_TITLE));
        Verify.equals("Offered file", fileName, actions.getOfferedName());
    }

    public void accept() {
        actions.clickAccept();
    }

    public void refuse() {
        actions.clickReject();
    }

    public void verifyTurnedDown(String fileName) {
        Verify.equals("Result", fileName + TURNED_DOWN, actions.awaitResult(fileName + TURNED_DOWN));
    }

    public void verifyReceived() {
        Verify.equals("Screen title", RECEIVED_TITLE, actions.awaitTitle(RECEIVED_TITLE));
    }

    public void verifyDelivered() {
        Verify.equals("Screen title", DELIVERED_TITLE, actions.awaitTitle(DELIVERED_TITLE));
    }
}
