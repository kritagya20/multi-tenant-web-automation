package com.web.automation.ui.driver;

import org.openqa.selenium.WebDriver;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

public class BrowserSessionTest {

    private final List<String> closed = new ArrayList<>();

    @AfterMethod
    public void reset() {
        BrowserSessions.quitOfTest();
        closed.clear();
    }

    @Test
    public void stepsRunInTheSessionsBrowserAndTheOldOneComesBack() {
        WebDriver first = browser("first", false);
        WebDriver second = browser("second", false);
        DriverManager.setDriver(first);

        Assert.assertSame(new BrowserSession("guest", second).call(DriverManager::getDriver), second);
        Assert.assertSame(DriverManager.getDriver(), first);
    }

    @Test
    public void theOldBrowserComesBackAfterAFailure() {
        WebDriver first = browser("first", false);
        DriverManager.setDriver(first);
        BrowserSession guest = new BrowserSession("guest", browser("second", false));

        Assert.assertThrows(AssertionError.class, () -> guest.run(() -> {
            throw new AssertionError("a failed check");
        }));
        Assert.assertSame(DriverManager.getDriver(), first);
    }

    @Test
    public void everyBrowserIsClosedEvenWhenOneFails() {
        BrowserSessions.add(new BrowserSession("one", browser("one", true)));
        BrowserSessions.add(new BrowserSession("two", browser("two", false)));

        BrowserSessions.quitOfTest();

        Assert.assertEquals(closed, List.of("one", "two"));
        Assert.assertTrue(BrowserSessions.ofTest().isEmpty());
        Assert.assertNull(DriverManager.getDriver());
    }

    @Test
    public void aBrowserWithATakenNameIsClosedAndRefused() {
        BrowserSessions.add(new BrowserSession("guest", browser("first", false)));

        Assert.assertThrows(IllegalArgumentException.class, () -> BrowserSessions.add(new BrowserSession("guest", browser("second", false))));
        Assert.assertEquals(closed, List.of("second"));
        Assert.assertEquals(BrowserSessions.ofTest().size(), 1);
    }

    @Test
    public void abortClosesTheBrowsersOfOtherThreads() throws InterruptedException {
        Thread other = new Thread(() -> BrowserSessions.add(new BrowserSession("elsewhere", browser("elsewhere", false))));
        other.start();
        other.join();

        BrowserSessions.quitAll();

        Assert.assertEquals(closed, List.of("elsewhere"));
    }

    // A browser that only notes that it was closed
    private WebDriver browser(String name, boolean failsToClose) {
        return (WebDriver) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{WebDriver.class}, (proxy, method, args) -> {
            if (method.getName().equals("quit")) {
                closed.add(name);
                if (failsToClose) {
                    throw new IllegalStateException("browser is gone");
                }
            }
            return null;
        });
    }
}
