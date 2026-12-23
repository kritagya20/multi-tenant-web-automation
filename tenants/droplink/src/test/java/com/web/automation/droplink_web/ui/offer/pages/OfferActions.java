package com.web.automation.droplink_web.ui.offer.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.FileActions;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;

import java.nio.file.Path;

public class OfferActions extends ScreenActions<OfferPage> {

    public OfferActions() {
        super(OfferPage::new);
    }

    public String awaitTitle(String title) {
        return awaitText(page.paired__title_heading, title);
    }

    public void chooseFile(Path file) {
        FileActions.uploadFile(WaitFactory.waitFor(page.file__pick_input, WaitType.PRESENCE), file.toString(), file.getFileName().toString());
    }

    // Whether the browser would report the same file as a new choice
    public boolean isFileInputEmpty() {
        return WaitFactory.waitFor(page.file__pick_input, WaitType.PRESENCE).getAttribute("value").isEmpty();
    }

    public String getOfferedName() {
        return textOf(page.file__name_text);
    }

    public void clickAccept() {
        ElementActions.clickBtn(page.file__accept_btn, "Accept");
    }

    public void clickReject() {
        ElementActions.clickBtn(page.file__reject_btn, "No thanks");
    }

    public String awaitResult(String text) {
        return awaitText(page.file__result_text, text);
    }
}
