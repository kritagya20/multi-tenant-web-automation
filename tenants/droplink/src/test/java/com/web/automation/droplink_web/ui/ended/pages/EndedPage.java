package com.web.automation.droplink_web.ui.ended.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** The last screen of a connection, or of a try to get one. */
public class EndedPage implements BasePage {

    private final DynamicLocatorHelper ended = new DynamicLocatorHelper("ended");

    public final By ended__title_heading = ended.customElement("h1", "title", "heading");
    public final By ended__reason_text = ended.customElement("p", "reason", "text");
    public final By file__received_section = new DynamicLocatorHelper("file").customElement("div", "received", "section");
}
