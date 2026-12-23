package com.web.automation.portfolio_site_portfolio.ui.footer.pages;

import com.web.automation.ui.base.BasePage;
import com.web.automation.ui.locator.DynamicLocatorHelper;
import org.openqa.selenium.By;

public class FooterPage implements BasePage {

    private final DynamicLocatorHelper footer = new DynamicLocatorHelper("footer");
    private final DynamicLocatorHelper socials = new DynamicLocatorHelper("socials");

    public final By footer__container_footer = footer.customElement("footer", "container", "footer");
    public final By footer__visitor_count = footer.customElement("strong", "visitor", "count");

    public final By socials__dock_link = socials.customElement("a", "dock", "link");
    public final By contact__email_link = new DynamicLocatorHelper("contact").customElement("a", "email", "link");
}
