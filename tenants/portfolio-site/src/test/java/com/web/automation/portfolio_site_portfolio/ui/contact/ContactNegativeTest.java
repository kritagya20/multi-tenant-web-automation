package com.web.automation.portfolio_site_portfolio.ui.contact;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.ContactMessages;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.contact.pages.ContactFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * Client-side validation of the contact form: each rejected value shows its own message under the field, focuses
 * that field and opens no mail client.
 */
public class ContactNegativeTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.CON_UI_101,
            description = "Sending an empty form shows the required message of every field and focuses the name",
            module = "Contact",
            type = "Negative",
            severity = "High",
            category = "Smoke",
            tags = {"contact", "form", "validation"}
    )
    @Test
    public void emptyFormShowsEveryRequiredMessage() {
        LoggerUtils.negativeFlow("Contact form - empty submit");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage("", "", "");
        contactFlow.verifyAllRequiredErrors();
        contactFlow.verifyMailClientNotOpened();
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_102,
            description = "A one-character name is rejected",
            module = "Contact",
            type = "Negative",
            severity = "Medium",
            category = "Regression",
            tags = {"contact", "form", "validation", "boundary"}
    )
    @Test
    public void shortNameIsRejected() {
        TestData testData = TestDataProvider.fromFile("ContactNegativeTest.json");

        LoggerUtils.negativeFlow("Contact form - name below two characters");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage(testData.getString("name"), testData.getString("email"), testData.getString("message"));
        contactFlow.verifyOnlyNameError(ContactMessages.NAME_TOO_SHORT);
        contactFlow.verifyMailClientNotOpened();
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_103,
            description = "Email addresses without a domain part are rejected",
            module = "Contact",
            type = "Negative",
            severity = "High",
            category = "Regression",
            tags = {"contact", "form", "validation"}
    )
    @Test
    public void invalidEmailIsRejected() {
        TestData testData = TestDataProvider.fromFile("ContactNegativeTest.json");

        LoggerUtils.negativeFlow("Contact form - invalid email addresses");

        ContactFlow contactFlow = new ContactFlow();
        for (String email : testData.getArray("emails")) {
            LoggerUtils.info("Trying email: " + email);
            contactFlow.submitMessage(testData.getString("name"), email, testData.getString("message"));
            contactFlow.verifyOnlyEmailError(ContactMessages.EMAIL_INVALID);
            contactFlow.verifyMailClientNotOpened();
        }
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_104,
            description = "A message shorter than five characters is rejected",
            module = "Contact",
            type = "Negative",
            severity = "Medium",
            category = "Regression",
            tags = {"contact", "form", "validation", "boundary"}
    )
    @Test
    public void shortMessageIsRejected() {
        TestData testData = TestDataProvider.fromFile("ContactNegativeTest.json");

        LoggerUtils.negativeFlow("Contact form - message below five characters");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage(testData.getString("name"), testData.getString("email"), testData.getString("message"));
        contactFlow.verifyOnlyMessageError(ContactMessages.MESSAGE_TOO_SHORT);
        contactFlow.verifyMailClientNotOpened();
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_105,
            description = "A name of spaces only counts as empty",
            module = "Contact",
            type = "Negative",
            severity = "Medium",
            category = "Regression",
            tags = {"contact", "form", "validation"}
    )
    @Test
    public void whitespaceOnlyNameIsRequired() {
        TestData testData = TestDataProvider.fromFile("ContactNegativeTest.json");

        LoggerUtils.negativeFlow("Contact form - whitespace-only name");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage(testData.getString("name"), testData.getString("email"), testData.getString("message"));
        contactFlow.verifyOnlyNameError(ContactMessages.NAME_REQUIRED);
        contactFlow.verifyMailClientNotOpened();
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_106,
            description = "Correcting a rejected field removes its message without another submit",
            module = "Contact",
            type = "Negative",
            severity = "Low",
            category = "Regression",
            tags = {"contact", "form", "validation"}
    )
    @Test
    public void errorClearsWhenFieldIsCorrected() {
        TestData testData = TestDataProvider.fromFile("ContactNegativeTest.json");

        LoggerUtils.negativeFlow("Contact form - message removed once the field is corrected");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage("", testData.getString("email"), testData.getString("message"));
        contactFlow.verifyNameErrorClearsOnTyping(testData.getString("corrected_name"));
    }
}
