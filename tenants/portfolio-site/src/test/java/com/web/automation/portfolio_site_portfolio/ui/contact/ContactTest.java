package com.web.automation.portfolio_site_portfolio.ui.contact;

import com.web.automation.core.annotation.TestInfo;
import com.web.automation.data.provider.TestData;
import com.web.automation.data.provider.TestDataProvider;
import com.web.automation.portfolio_site_portfolio.constants.PortfolioTestIds;
import com.web.automation.portfolio_site_portfolio.ui.contact.pages.ContactFlow;
import com.web.automation.ui.setup.BrowserSetup;
import com.web.automation.utils.TestDataFactory;
import com.web.automation.utils.logger.LoggerUtils;
import org.testng.annotations.Test;

/**
 * The contact form has no backend: a valid submit builds a mailto: link and hands it to the visitor's mail client.
 * The link is intercepted and checked, so no mail client opens and nothing is sent.
 */
public class ContactTest extends BrowserSetup {

    @TestInfo(
            id = PortfolioTestIds.CON_UI_001,
            description = "A valid message opens the mail client with the visitor's name, email and message",
            module = "Contact",
            type = "Positive",
            severity = "Critical",
            category = "Smoke",
            tags = {"contact", "form", "mailto"}
    )
    @Test
    public void validMessageOpensMailClient() {
        TestData testData = TestDataProvider.fromFile("ContactTest.json");
        String name = testData.getOr("name", () -> TestDataFactory.randomName("Visitor", 5));
        String email = testData.getString("email");
        String message = testData.getString("message");

        LoggerUtils.positiveFlow("Contact form - valid message");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage(name, email, message);
        contactFlow.verifyMailClientOpened(name, email, message);
    }

    @TestInfo(
            id = PortfolioTestIds.CON_UI_002,
            description = "A two-character name and a five-character message are the shortest values the form accepts",
            module = "Contact",
            type = "Positive",
            severity = "Medium",
            category = "Regression",
            tags = {"contact", "form", "boundary"}
    )
    @Test
    public void minimumLengthValuesAreAccepted() {
        TestData testData = TestDataProvider.fromFile("ContactTest.json");
        String name = testData.getString("name");
        String email = testData.getString("email");
        String message = testData.getString("message");

        LoggerUtils.positiveFlow("Contact form - shortest accepted values");

        ContactFlow contactFlow = new ContactFlow();
        contactFlow.submitMessage(name, email, message);
        contactFlow.verifyMailClientOpened(name, email, message);
    }
}
