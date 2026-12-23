package com.web.automation.portfolio_site_portfolio.constants;

/**
 * Texts the contact form shows: the inline validation messages under each field and the toast shown after a valid
 * submit hands the message to the mail client.
 */
public final class ContactMessages {

    private ContactMessages() {
    }

    public static final String NAME_REQUIRED = "Your name is required";
    public static final String NAME_TOO_SHORT = "Name must be at least 2 characters";
    public static final String EMAIL_REQUIRED = "Your email address is required";
    public static final String EMAIL_INVALID = "Please enter a valid email (e.g. name@domain.com)";
    public static final String MESSAGE_REQUIRED = "Message is required";
    public static final String MESSAGE_TOO_SHORT = "Message must be at least 5 characters";

    public static final String OPENING_MAIL_CLIENT = "Opening mail client to transmit signal";

    // The mail the form opens: subject and body as the site builds them
    public static String mailSubject(String name) {
        return "Portfolio transmission from " + name;
    }

    public static String mailBody(String name, String email, String message) {
        return message + "\n\n\u2014 " + name + " (" + email + ")";
    }
}
