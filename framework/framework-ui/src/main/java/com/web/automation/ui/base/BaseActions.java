package com.web.automation.ui.base;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.browser.BrowserActions;
import org.openqa.selenium.support.PageFactory;

import java.util.function.Supplier;

/**
 * Common base for platform *Actions classes: driver-null check, PageFactory init and the page-ready wait were
 * previously hand-copied into every Actions class. Credentials are not here: they come from the suite parameters
 * {@code user} and {@code password}. Subclasses supply their Page type and constructor reference:
 *
 * <pre>{@code
 * public class LoginActions extends BaseActions<LoginPage> {
 *     public LoginActions() {
 *         super(LoginPage::new);
 *     }
 * }
 * }</pre>
 */
public abstract class BaseActions<P extends BasePage> {

    protected final P page;

    protected BaseActions(Supplier<P> pageSupplier) {
        if (DriverManager.getDriver() == null) {
            throw new RuntimeException("Driver not initialised. Cannot create " + getClass().getSimpleName() + ".");
        }
        this.page = pageSupplier.get();
        PageFactory.initElements(DriverManager.getDriver(), this.page);
    }

    public void waitForPageReady() {
        BrowserActions.waitForPageReady();
    }
}
