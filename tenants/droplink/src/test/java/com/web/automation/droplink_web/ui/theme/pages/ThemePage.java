package com.web.automation.droplink_web.ui.theme.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class ThemePage implements BasePage {

    public final By header__theme_btn = new DynamicLocatorHelper("header").button("theme");
}
