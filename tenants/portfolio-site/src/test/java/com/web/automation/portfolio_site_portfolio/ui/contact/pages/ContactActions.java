package com.web.automation.portfolio_site_portfolio.ui.contact.pages;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.ElementStateQueries;
import com.web.automation.ui.actions.InputActions;
import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import java.util.List;

public class ContactActions extends BaseActions<ContactPage> {

    public ContactActions() {
        super(ContactPage::new);
    }

    public void scrollToContactSection() {
        ElementActions.scrollToElement(WaitFactory.waitFor(page.contact__container_section, WaitType.PRESENCE));
    }

    public void enterName(String name) {
        InputActions.enterData(page.contact__name_input, "Name", name);
    }

    public void enterEmail(String email) {
        InputActions.enterData(page.contact__email_input, "Email", email);
    }

    public void enterMessage(String message) {
        InputActions.enterData(page.contact__message_textarea, "Message", message);
    }

    public void clickSend() {
        ElementActions.clickBtn(page.contact__submit_btn, "Send");
    }

    // The address the "email me" channel link opens, without the mailto: scheme
    public String getContactEmailAddress() {
        String href = WaitFactory.waitFor(page.contact__email_link, WaitType.PRESENCE).getAttribute("href");
        return href.replaceFirst("(?i)^mailto:", "");
    }

    public String getNameError() {
        return ElementStateQueries.getText(page.contact__nameError_text);
    }

    public String getEmailError() {
        return ElementStateQueries.getText(page.contact__emailError_text);
    }

    public String getMessageError() {
        return ElementStateQueries.getText(page.contact__messageError_text);
    }

    public int getVisibleErrorCount() {
        List<WebElement> errors = DriverManager.getDriver().findElements(page.contact__anyError_text);
        return (int) errors.stream().filter(WebElement::isDisplayed).count();
    }

    // The aria-invalid state the form sets on a field it rejected
    public boolean isMarkedInvalid(By field) {
        return "true".equals(WaitFactory.waitFor(field, WaitType.PRESENCE).getAttribute("aria-invalid"));
    }

    // True when the field has keyboard focus
    public boolean hasFocus(By field) {
        WebElement element = WaitFactory.waitFor(field, WaitType.PRESENCE);
        return element.equals(DriverManager.getDriver().switchTo().activeElement());
    }

    public boolean isErrorShown(By error) {
        return ElementStateQueries.isElementPresent(error, 2);
    }

    public boolean isErrorGone(By error) {
        return DriverManager.getDriver().findElements(error).isEmpty();
    }
}
