package com.web.automation.droplink_web.ui.invite.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

/** The creator's invitation: link, QR code and code, and the file that waits to be sent. */
public class InvitePage implements BasePage {

    private final DynamicLocatorHelper host = new DynamicLocatorHelper("host");
    private final DynamicLocatorHelper file = new DynamicLocatorHelper("file");

    public final By host__title_heading = host.customElement("h1", "title", "heading");
    public final By host__code_text = host.customElement("p", "code", "text");
    public final By host__copyLink_btn = host.button("copyLink");
    public final By host__copyResult_text = host.customElement("p", "copyResult", "text");
    public final By host__share_btn = host.button("share");
    public final By host__qr_image = By.cssSelector("svg[data-testid='host__qr_image']"); // XPath finds no svg by its plain name
    public final By host__timeLeft_text = host.customElement("span", "timeLeft", "text");
    public final By host__cancel_btn = host.button("cancel");

    public final By file__details_card = file.customElement("div", "details", "card");
    public final By file__name_text = file.customElement("bdi", "name", "text");
    public final By file__type_text = file.customElement("p", "type", "text");
}
