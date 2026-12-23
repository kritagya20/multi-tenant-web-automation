package com.web.automation.ui.browser;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chromium.ChromiumDriver;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.web.automation.ui.driver.DriverManager;

public class BrowserNetwork {

    private BrowserNetwork() {}

    private static ChromiumDriver getChromiumDriver() {
        WebDriver driver = DriverManager.getDriver();
        if (!(driver instanceof ChromiumDriver)) {
            throw new IllegalArgumentException("BrowserNetwork currently supports only Chromium-based browsers (Chrome/Edge).");
        }
        ChromiumDriver chromiumDriver = (ChromiumDriver) driver;
        chromiumDriver.executeCdpCommand("Network.enable", new HashMap<>());
        return chromiumDriver;
    }

    /**
     * Simulates custom network conditions.
     *
     * @param latency       Latency in milliseconds
     * @param downloadKbps  Download speed in kbps
     * @param uploadKbps    Upload speed in kbps
     */
    public static void throttleNetwork(int latency, int downloadKbps, int uploadKbps) {

        Map<String, Object> params = new HashMap<>();

        params.put("offline", false);
        params.put("latency", latency);

        // Chrome expects bytes/sec
        params.put("downloadThroughput", (downloadKbps * 1024) / 8.0);
        params.put("uploadThroughput", (uploadKbps * 1024) / 8.0);

        // Required by newer Chrome versions
        params.put("connectionType", "cellular3g");

        getChromiumDriver().executeCdpCommand(
                "Network.emulateNetworkConditions",
                params
        );
    }

    //Simulates offline mode.
    public static void goOffline() {

        Map<String, Object> params = new HashMap<>();

        params.put("offline", true);
        params.put("latency", 0);
        params.put("downloadThroughput", 0);
        params.put("uploadThroughput", 0);

        getChromiumDriver().executeCdpCommand(
                "Network.emulateNetworkConditions",
                params
        );
    }

    //Restores normal network.
    public static void resetNetwork() {

        Map<String, Object> params = new HashMap<>();

        params.put("offline", false);
        params.put("latency", 0);

        // -1 disables throttling
        params.put("downloadThroughput", -1);
        params.put("uploadThroughput", -1);

        params.put("connectionType", "wifi");

        getChromiumDriver().executeCdpCommand(
                "Network.emulateNetworkConditions",
                params
        );
    }

    //Blocks network requests for specific URLs.
    public static void blockUrls(String... urls) {

        Map<String, Object> params = new HashMap<>();

        params.put("urls", List.of(urls));

        getChromiumDriver().executeCdpCommand(
                "Network.setBlockedURLs",
                params
        );
    }

    /**
     * Slow 3G
     * 400ms latency
     * 400 kbps download
     * 400 kbps upload
     */
    public static void slow3G() {
        throttleNetwork(400, 400, 400);
    }

    public static void fast3G() {
        throttleNetwork(150, 1600, 750);
    }

    public static void fourG() {
        throttleNetwork(50, 4000, 3000);
    }

    public static void verySlow() {
        throttleNetwork(1000, 100, 100);
    }
}