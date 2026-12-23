package com.web.automation.ui.locator;

/**
 * Centralized repository for toast / alert notification locators across platforms.
 * Provides generic container XPaths and close button locators; app-specific XPaths belong in the app's own module.
 */
public final class ToastLocators {

    private ToastLocators() {
        // Prevent instantiation of utility class
    }

    // Universal generic toast container XPath (role=alert, Bootstrap, React portals). Apps with their own toast markup
    // keep that XPath in their own constants and pass it to MessageAssertions.verifyToastMsg(message, xpath).
    public static final String GENERIC_TOAST = "//*[@role='alert' or @id='hide-toaster' or contains(@class, 'toaster-show') or contains(@class, 'alert-dismissible') or contains(@class, 'toast')]";

    // Bootstrap standard alert dismissible container XPath.
    public static final String BOOTSTRAP_ALERT = "//div[contains(@class, 'alert-dismissible') or (contains(@class, 'alert') and @role='alert')]";

    // React-Toastify container XPath.
    public static final String REACT_TOASTIFY = "//div[contains(@class, 'Toastify__toast')]";

    // Universal close button XPath supporting standard Bootstrap, .toaster-btn-close and aria labels.
    public static final String DEFAULT_CLOSE_BTN = "//button[contains(@class, 'btn-close') or contains(@class, 'toaster-btn-close') or @aria-label='btn-close' or @data-bs-dismiss='alert']";
}
