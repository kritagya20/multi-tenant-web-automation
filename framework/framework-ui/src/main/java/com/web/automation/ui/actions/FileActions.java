package com.web.automation.ui.actions;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.Assert;

import java.io.File;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class FileActions {

    //Uploads a file using the provided container element, which should contain an <input type="file"> element.
    public static void uploadFile(WebElement containerElement, String filePath, String... fileName) {
        WebDriver driver = DriverManager.getDriver();

        try {
            List<WebElement> fileInputs;

            fileInputs = containerElement.findElements(By.xpath("./self::input[@type='file'] | .//input[@type='file']"));

            for (WebElement fileInput : fileInputs) {
                if (!fileInput.isDisplayed() || !fileInput.isEnabled()) {
                    ((JavascriptExecutor) driver).executeScript("arguments[0].style.display = 'block';", fileInput);
                }

                fileInput.sendKeys(filePath);

                String message = (fileName.length > 0)
                        ? "Uploaded file successfully: " + fileName[0]
                        : "Uploaded file successfully";

                LoggerUtils.info(message);
                return;
            }

            throw new RuntimeException("No input[type='file'] found inside provided container element.");

        } catch (Exception e) {
            LoggerUtils.error("File upload failed inside the provided container element.", e);
            throw e;
        }
    }

    // Get absolute file path
    public static String getAbsFilePath(String fileName) {
        try{

            URL resUrl = Objects.requireNonNull(FileActions.class.getClassLoader().getResource(fileName),
                    "File not found: " + fileName);

            return new File(resUrl.toURI()).getAbsolutePath();

        } catch (Exception e) {
            Assert.fail("Failed to getConfigData absolute file path: " + e.getMessage());
            return null;
        }
    }
}
