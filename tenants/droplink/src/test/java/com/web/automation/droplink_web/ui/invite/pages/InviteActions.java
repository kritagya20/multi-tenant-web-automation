package com.web.automation.droplink_web.ui.invite.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;
import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.OutputType;

public class InviteActions extends ScreenActions<InvitePage> {

    public InviteActions() {
        super(InvitePage::new);
    }

    public String awaitTitle(String title) {
        return awaitText(page.host__title_heading, title);
    }

    // Not logged: the code lets a stranger ask to join
    public String getCode() {
        return WaitFactory.waitFor(page.host__code_text, WaitType.VISIBLE).getText();
    }

    public void clickCopyLink() {
        ElementActions.clickBtn(page.host__copyLink_btn, "Copy the link");
    }

    public String awaitCopyButton(String text) {
        return awaitText(page.host__copyLink_btn, text);
    }

    public String awaitCopyResult(String text) {
        return awaitText(page.host__copyResult_text, text);
    }

    public void clickShare() {
        ElementActions.clickBtn(page.host__share_btn, "Send the link");
    }

    // The QR code as a camera sees it
    public byte[] photographQrCode() {
        return WaitFactory.waitFor(page.host__qr_image, WaitType.VISIBLE).getScreenshotAs(OutputType.BYTES);
    }

    // The time the invitation has left
    public int getSecondsLeft() {
        String[] time = WaitFactory.waitFor(page.host__timeLeft_text, WaitType.VISIBLE).getText().split(":");
        return Integer.parseInt(time[0]) * 60 + Integer.parseInt(time[1]);
    }

    public boolean awaitLessThan(int seconds) {
        return awaitThat(() -> getSecondsLeft() < seconds);
    }

    public boolean isFileShown() {
        return isPresent(page.file__details_card);
    }

    public String getFileName() {
        return WaitFactory.waitFor(page.file__name_text, WaitType.VISIBLE).getText();
    }

    public String getFileType() {
        return WaitFactory.waitFor(page.file__type_text, WaitType.VISIBLE).getText();
    }

    public void clickCancel() {
        ElementActions.clickBtn(page.host__cancel_btn, "Cancel invitation");
    }
}
