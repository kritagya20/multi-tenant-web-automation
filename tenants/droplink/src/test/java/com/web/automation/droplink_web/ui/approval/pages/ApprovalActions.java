package com.web.automation.droplink_web.ui.approval.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;

public class ApprovalActions extends ScreenActions<ApprovalPage> {

    public ApprovalActions() {
        super(ApprovalPage::new);
    }

    public String awaitQuestion(String title) {
        return awaitText(page.host__title_heading, title);
    }

    public String getNumberAskedAbout() {
        return textOf(page.host__check_text);
    }

    public void clickApprove() {
        ElementActions.clickBtn(page.host__approve_btn, "Same number, let them in");
    }

    public void clickDeny() {
        ElementActions.clickBtn(page.host__deny_btn, "Not the same, or not sure");
    }

    public String awaitAsking(String title) {
        return awaitText(page.asking__title_heading, title);
    }

    public String getOwnNumber() {
        return textOf(page.asking__check_text);
    }

    public void clickCancel() {
        ElementActions.clickBtn(page.asking__cancel_btn, "Cancel request");
    }
}
