package com.web.automation.droplink_web.ui.dialog.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** A window over the page; all of them are built alike and differ in the first part of their test ids. */
public class DialogPage implements BasePage {

    public final By window_modal;
    public final By title_heading;
    public final By close_btn;

    public DialogPage(String name) {
        DynamicLocatorHelper dialog = new DynamicLocatorHelper(name);
        this.window_modal = dialog.customElement("dialog", "window", "modal");
        this.title_heading = dialog.customElement("h2", "title", "heading");
        this.close_btn = dialog.button("close");
    }
}
