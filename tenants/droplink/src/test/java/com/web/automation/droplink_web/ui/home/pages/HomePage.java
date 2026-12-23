package com.web.automation.droplink_web.ui.home.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** The first screen: hand over a file, or get one with a code. */
public class HomePage implements BasePage {

    private final DynamicLocatorHelper home = new DynamicLocatorHelper("home");

    public final By home__title_heading = home.customElement("h1", "title", "heading");
    public final By home__problem_text = home.customElement("p", "problem", "text");
    public final By home__create_btn = home.button("create");
    public final By file__pick_input = new DynamicLocatorHelper("file").input("pick");
}
