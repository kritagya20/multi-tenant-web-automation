package com.web.automation.droplink_web.ui.offer.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** One file between two connected devices, on either side. */
public class OfferPage implements BasePage {

    private final DynamicLocatorHelper file = new DynamicLocatorHelper("file");

    public final By paired__title_heading = new DynamicLocatorHelper("paired").customElement("h1", "title", "heading");
    public final By file__pick_input = file.input("pick");
    public final By file__name_text = file.customElement("bdi", "name", "text");
    public final By file__accept_btn = file.button("accept");
    public final By file__reject_btn = file.button("reject");
    public final By file__result_text = file.customElement("p", "result", "text");
}
