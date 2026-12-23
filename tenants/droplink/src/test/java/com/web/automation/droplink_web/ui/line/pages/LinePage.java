package com.web.automation.droplink_web.ui.line.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** Two connected devices: the picture of the line between them, and whether it was checked. */
public class LinePage implements BasePage {

    private final DynamicLocatorHelper paired = new DynamicLocatorHelper("paired");

    public final By header__container_section = new DynamicLocatorHelper("header").customElement("header", "container", "section");
    public final By paired__title_heading = paired.customElement("h1", "title", "heading");
    public final By paired__lineStatus_btn = paired.button("lineStatus");
    public final By paired__notChecked_text = paired.customElement("p", "notChecked", "text");
}
