package com.web.automation.droplink_web.ui.approval.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** The moment before two devices are connected: the joiner waits with a number, the creator is asked about it. */
public class ApprovalPage implements BasePage {

    private final DynamicLocatorHelper host = new DynamicLocatorHelper("host");
    private final DynamicLocatorHelper asking = new DynamicLocatorHelper("asking");

    // The creator's side
    public final By host__title_heading = host.customElement("h1", "title", "heading");
    public final By host__check_text = host.customElement("p", "check", "text");
    public final By host__approve_btn = host.button("approve");
    public final By host__deny_btn = host.button("deny");

    // The joiner's side
    public final By asking__title_heading = asking.customElement("h1", "title", "heading");
    public final By asking__check_text = asking.customElement("p", "check", "text");
    public final By asking__cancel_btn = asking.button("cancel");
}
