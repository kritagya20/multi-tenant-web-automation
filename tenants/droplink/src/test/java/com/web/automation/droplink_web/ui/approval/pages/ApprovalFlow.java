package com.web.automation.droplink_web.ui.approval.pages;

import com.web.automation.utils.Verify;

/** Letting somebody in: both people compare a number, then the creator decides. */
public class ApprovalFlow {

    private static final String ASKING_TITLE = "Tell them your number";
    private static final String QUESTION_TITLE = "Is this them?";
    private static final String NUMBER = "[0-9]{3}";

    private final ApprovalActions actions;

    public ApprovalFlow() {
        this.actions = new ApprovalActions();
    }

    // On the joiner's device; returns the number to tell the creator
    public String verifyAsking() {
        Verify.equals("Screen title", ASKING_TITLE, actions.awaitAsking(ASKING_TITLE));
        String number = actions.getOwnNumber();
        Verify.isTrue("The number has 3 digits", number.matches(NUMBER));
        return number;
    }

    // On the creator's device
    public void verifyAskedAbout(String number) {
        Verify.equals("Screen title", QUESTION_TITLE, actions.awaitQuestion(QUESTION_TITLE));
        Verify.equals("Number of the person at the door", number, actions.getNumberAskedAbout());
    }

    public void approve() {
        actions.clickApprove();
    }

    public void refuse() {
        actions.clickDeny();
    }

    public void walkAway() {
        actions.clickCancel();
    }
}
