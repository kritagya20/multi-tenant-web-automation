package com.web.automation.droplink_web.ui.join.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** Answering an invitation: the opened link, or the code typed on the first screen. */
public class JoinPage implements BasePage {

    private final DynamicLocatorHelper home = new DynamicLocatorHelper("home");

    public final By home__title_heading = home.customElement("h1", "title", "heading");
    public final By home__joinInvite_btn = home.button("joinInvite");
    public final By home__forgetInvite_btn = home.button("forgetInvite");
    public final By home__inviteCode_text = home.customElement("span", "inviteCode", "text");
    public final By home__damagedLink_text = home.customElement("p", "damagedLink", "text");

    public final By home__code_input = home.input("code");
    public final By home__join_btn = home.button("join");
    public final By home__codeError_text = home.customElement("p", "codeError", "text");
}
