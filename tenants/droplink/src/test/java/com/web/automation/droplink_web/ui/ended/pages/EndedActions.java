package com.web.automation.droplink_web.ui.ended.pages;

import com.web.automation.droplink_web.helpers.ScreenActions;

public class EndedActions extends ScreenActions<EndedPage> {

    public EndedActions() {
        super(EndedPage::new);
    }

    public String awaitTitle(String title) {
        return awaitText(page.ended__title_heading, title);
    }

    public String getReason() {
        return textOf(page.ended__reason_text);
    }

    public boolean isFileReceived() {
        return isPresent(page.file__received_section);
    }
}
