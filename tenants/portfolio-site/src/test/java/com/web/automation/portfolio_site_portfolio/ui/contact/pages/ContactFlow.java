package com.web.automation.portfolio_site_portfolio.ui.contact.pages;

import com.web.automation.portfolio_site_portfolio.constants.ContactMessages;
import com.web.automation.ui.actions.MessageAssertions;
import com.web.automation.ui.browser.ExternalNavigations;
import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public class ContactFlow {

    private final ContactActions actions;

    public ContactFlow() {
        this.actions = new ContactActions();
    }

    // Fills the form and presses Send. External navigations are recorded first, so a valid submit opens no mail client.
    public void submitMessage(String name, String email, String message) {
        actions.scrollToContactSection();
        ExternalNavigations.startRecording();
        actions.enterName(name);
        actions.enterEmail(email);
        actions.enterMessage(message);
        actions.clickSend();
    }

    // The form handed a mailto: link with the visitor's message to the mail client, and told the visitor so
    public void verifyMailClientOpened(String name, String email, String message) {
        String mailto = ExternalNavigations.awaitFirst(5);
        LoggerUtils.info("Mail link opened by the form: " + mailto);

        URI uri = URI.create(mailto);
        Map<String, String> query = parseQuery(uri.getRawSchemeSpecificPart());
        String recipient = uri.getRawSchemeSpecificPart().split("\\?", 2)[0];

        Verify.equals("Mail scheme", "mailto", uri.getScheme());
        Verify.equalsIgnoreCase("Recipient", actions.getContactEmailAddress(), recipient);
        Verify.equals("Subject", ContactMessages.mailSubject(name.trim()), query.get("subject"));
        Verify.equals("Body", ContactMessages.mailBody(name.trim(), email.trim(), message.trim()), query.get("body"));

        MessageAssertions.verifyToastMsg(ContactMessages.OPENING_MAIL_CLIENT, new ContactPage().toast__feedback_toast);
    }

    // The form stayed on the page: nothing was handed to a mail client
    public void verifyMailClientNotOpened() {
        Verify.isTrue("No mail link was opened", ExternalNavigations.recorded().isEmpty());
    }

    public void verifyOnlyNameError(String expected) {
        verifySingleError(new ContactPage().contact__name_input, expected, actions.getNameError());
    }

    public void verifyOnlyEmailError(String expected) {
        verifySingleError(new ContactPage().contact__email_input, expected, actions.getEmailError());
    }

    public void verifyOnlyMessageError(String expected) {
        verifySingleError(new ContactPage().contact__message_textarea, expected, actions.getMessageError());
    }

    // An empty form: every field reports its own "required" message and focus goes to the first field
    public void verifyAllRequiredErrors() {
        ContactPage page = new ContactPage();
        Verify.equals("Name error", ContactMessages.NAME_REQUIRED, actions.getNameError());
        Verify.equals("Email error", ContactMessages.EMAIL_REQUIRED, actions.getEmailError());
        Verify.equals("Message error", ContactMessages.MESSAGE_REQUIRED, actions.getMessageError());
        Verify.isTrue("Name field marked invalid", actions.isMarkedInvalid(page.contact__name_input));
        Verify.isTrue("Email field marked invalid", actions.isMarkedInvalid(page.contact__email_input));
        Verify.isTrue("Message field marked invalid", actions.isMarkedInvalid(page.contact__message_textarea));
        Verify.isTrue("Focus moved to the name field", actions.hasFocus(page.contact__name_input));
    }

    // Typing into a rejected field clears its message straight away, before the next submit
    public void verifyNameErrorClearsOnTyping(String name) {
        ContactPage page = new ContactPage();
        Verify.isTrue("Name error shown before typing", actions.isErrorShown(page.contact__nameError_text));
        actions.enterName(name);
        Verify.isTrue("Name error removed after typing", actions.isErrorGone(page.contact__nameError_text));
        Verify.isFalse("Name field no longer marked invalid", actions.isMarkedInvalid(page.contact__name_input));
    }

    // Exactly one message is shown, it is the expected one, and focus is on the field it belongs to
    private void verifySingleError(By field, String expected, String actual) {
        Verify.equals("Validation message", expected, actual);
        Verify.equals("Number of validation messages", "1", String.valueOf(actions.getVisibleErrorCount()));
        Verify.isTrue("Rejected field marked invalid", actions.isMarkedInvalid(field));
        Verify.isTrue("Focus moved to the rejected field", actions.hasFocus(field));
    }

    // subject=...&body=... of a mailto: link, decoded. encodeURIComponent never writes '+', so a '+' is a literal plus.
    private static Map<String, String> parseQuery(String schemeSpecificPart) {
        Map<String, String> values = new LinkedHashMap<>();
        String[] parts = schemeSpecificPart.split("\\?", 2);
        if (parts.length < 2) {
            return values;
        }
        for (String pair : parts[1].split("&")) {
            String[] keyValue = pair.split("=", 2);
            String value = keyValue.length > 1 ? keyValue[1] : "";
            values.put(keyValue[0], URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8));
        }
        return values;
    }
}
