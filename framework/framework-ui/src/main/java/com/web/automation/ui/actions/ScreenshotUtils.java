package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.reporting.extent.ExtentReportListener;
import com.web.automation.utils.logger.LoggerUtils;
import org.apache.commons.io.FileUtils;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

// Screenshot capture utility creating timestamped screenshots inside the active run directory.
public final class ScreenshotUtils {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private ScreenshotUtils() {}

    // Resolves target screenshot directory inside the active report run folder (ExtentReports/<timestamp>/Screenshots)
    public static String getScreenshotsDir() {
        String baseDir = ExtentReportListener.getReportBaseDir();
        if (baseDir != null && !baseDir.isBlank()) {
            return Paths.get(baseDir, "Screenshots").toString();
        }
        return Paths.get("ExtentReports", "Screenshots").toString();
    }

    public static String captureAndAttach(String name) {
        String targetDir = getScreenshotsDir();
        File screenshot = captureToFile(targetDir, name);
        if (screenshot == null) return null;
        return attach(screenshot, name);
    }

    // Saves a picture made by the caller next to the screenshots and attaches it like one
    public static String saveAndAttach(BufferedImage image, String name) {
        try {
            Files.createDirectories(Paths.get(getScreenshotsDir()));
            File dest = newFile(getScreenshotsDir(), name);
            ImageIO.write(image, "png", dest);
            return attach(dest, name);
        } catch (IOException e) {
            LoggerUtils.error("Failed saving screenshot", e);
            return null;
        }
    }

    private static String attach(File screenshot, String name) {
        try {
            if (ExtentReportListener.getCurrentTestNode() != null) {
                // Return relative path for Extent report HTML embedding
                String relativePath = "Screenshots/" + screenshot.getName();
                ExtentReportListener.getCurrentTestNode()
                        .addScreenCaptureFromPath(relativePath, name);
            }
        } catch (Exception e) {
            LoggerUtils.warn("Could not attach screenshot to report: " + e.getMessage());
        }

        return screenshot.getAbsolutePath();
    }

    public static byte[] captureAsBytes() {
        WebDriver driver = DriverManager.getDriver();
        if (driver == null) return null;
        try {
            return ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        } catch (Exception e) {
            LoggerUtils.error("Failed capturing screenshot as bytes", e);
            return null;
        }
    }

    public static File captureToFile(String outputDir, String name) {
        WebDriver driver = DriverManager.getDriver();
        if (driver == null) return null;

        try {
            Files.createDirectories(Paths.get(outputDir));

            File dest = newFile(outputDir, name);

            File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            FileUtils.copyFile(src, dest);

            LoggerUtils.debugger("Screenshot saved: " + dest.getAbsolutePath());
            return dest;
        } catch (IOException e) {
            LoggerUtils.error("Failed saving screenshot", e);
            return null;
        }
    }

    public static String captureBase64() {
        byte[] bytes = captureAsBytes();
        if (bytes == null) return null;
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private static File newFile(String dir, String name) {
        return Paths.get(dir, sanitize(name) + "_" + LocalDateTime.now().format(TS_FORMAT) + ".png").toFile();
    }

    private static String sanitize(String name) {
        return name == null ? "screenshot" : name.replaceAll("[^a-zA-Z0-9_-]", "_");
    }
}
