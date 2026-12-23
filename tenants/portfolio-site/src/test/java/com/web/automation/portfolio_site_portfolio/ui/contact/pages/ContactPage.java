package com.web.automation.portfolio_site_portfolio.ui.contact.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class ContactPage implements BasePage {

    private final DynamicLocatorHelper contact = new DynamicLocatorHelper("contact");

    public final By contact__container_section = contact.customElement("section", "container", "section");
    public final By contact__email_link = contact.customElement("a", "email", "link");
    public final By contact__phone_link = contact.customElement("a", "phone", "link");
    public final By contact__resume_link = contact.customElement("a", "resume", "link");

    public final By contact__name_input = contact.input("name");
    public final By contact__email_input = contact.input("email");
    public final By contact__message_textarea = contact.textarea("message");
    public final By contact__submit_btn = contact.button("submit");

    // The inline validation messages carry no test id; their ids are what aria-describedby of each field points at
    public final By contact__nameError_text = By.id("contact-name-error");
    public final By contact__emailError_text = By.id("contact-email-error");
    public final By contact__messageError_text = By.id("contact-msg-error");
    public final By contact__anyError_text = By.cssSelector("#contact .field-error-msg");

    public final By toast__feedback_toast = new DynamicLocatorHelper("toast").customElement("div", "feedback", "toast");
}
