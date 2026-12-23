package com.web.automation.droplink_web.ui.security.pages;

import com.web.automation.ui.base.BaseActions;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.ui.wait.FluentWaitConfig;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import org.openqa.selenium.JavascriptExecutor;

import java.util.ArrayList;
import java.util.List;

public class SecurityActions extends BaseActions<SecurityPage> {

    public SecurityActions() {
        super(SecurityPage::new);
    }

    // Everything the page has loaded or connected to so far
    public List<String> getContactedAddresses() {
        List<String> addresses = new ArrayList<>(WebSocketRecorder.openedAddresses());
        for (Object name : (List<?>) js().executeScript(
                "return performance.getEntriesByType('resource').map(function (entry) { return entry.name; });")) {
            addresses.add(String.valueOf(name));
        }
        return addresses;
    }

    public String getScriptAddress() {
        return WaitFactory.waitFor(page.page__code_script, WaitType.PRESENCE).getAttribute("src");
    }

    // Opens a file of the site as a page: the site's policy lets no script fetch it
    public void openFile(String address) {
        DriverManager.getDriver().get(address);
    }

    // The HTTP status the opened file was answered with
    public int getStatus() {
        return ((Number) js().executeScript("return performance.getEntriesByType('navigation')[0].responseStatus;")).intValue();
    }

    public List<WebSocketRecorder.Message> getServerMessages() {
        return WebSocketRecorder.messages();
    }

    // The names of everything the page keeps in this browser: storage of both kinds, cookies and databases
    public List<String> getKeptNames() {
        List<String> names = new ArrayList<>();
        for (Object name : (List<?>) js().executeAsyncScript(
                "var done = arguments[arguments.length - 1];"
                        + "var names = Object.keys(localStorage).concat(Object.keys(sessionStorage));"
                        + "if (document.cookie !== '') { names.push('cookie ' + document.cookie.split('=')[0]); }"
                        + "indexedDB.databases().then(function (list) { done(names.concat(list.map(function (d) { return d.name; }))); });")) {
            names.add(String.valueOf(name));
        }
        return names;
    }

    public String getAddress() {
        return DriverManager.getDriver().getCurrentUrl();
    }

    // Both lists of results of the attack page, once their last lines are there
    public List<String> awaitAttackResults(int timeoutSeconds) {
        FluentWaitConfig.getWait(timeoutSeconds).withMessage("The attack page did not finish")
                .until(driver -> readAttackResults().stream().allMatch(text -> text.endsWith("PASSED") || text.endsWith("FAILED")));
        return readAttackResults();
    }

    private List<String> readAttackResults() {
        return List.of(DriverManager.getDriver().findElement(page.attack__results_text).getText().trim(),
                DriverManager.getDriver().findElement(page.attack__fileResults_text).getText().trim());
    }

    public String getFileText() {
        return (String) js().executeScript("return document.body.textContent;");
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
