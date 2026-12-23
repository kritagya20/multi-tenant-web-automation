package com.web.automation.droplink_web.ui.security.pages;

import com.web.automation.ui.base.BasePage;
import org.openqa.selenium.By;

public class SecurityPage implements BasePage {

    // The results on Droplink's own attack page
    public final By attack__results_text = By.id("results");
    public final By attack__fileResults_text = By.id("fileResults");

    // The page's own code; the build gives it a new name each time and it has no test id
    public final By page__code_script = By.cssSelector("script[type='module'][src]");
}
