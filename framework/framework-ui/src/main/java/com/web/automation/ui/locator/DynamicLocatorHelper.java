package com.web.automation.ui.locator;

import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.List;

/**
 * Builds locators from test ids spelled by {@link TestIdNaming}, in the attribute {@link TestIdAttribute} names.
 * One instance per screen or section prefix: {@code new DynamicLocatorHelper("contact").input("name")} finds
 * {@code //input[@data-testid='contact__name_input']}.
 */
public class DynamicLocatorHelper {

    private final String prefix;

    public DynamicLocatorHelper(String prefix) {
        this.prefix = prefix != null ? prefix.trim() : "";
    }

    public String getPrefix() {
        return prefix;
    }

    // --- Inputs & Textareas ---

    public By input(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "input");
        String xpath = "//input[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By textarea(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "textarea");
        String xpath = "//textarea[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- File Input ---

    public By fileInput(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "fileInput");
        String xpath = "//input[@type='file' and " + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- Date Picker ---

    public By datePicker(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "datePicker");
        String xpath = "//input[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- Buttons & Common Actions ---

    public By button(String actionName) {
        String testId = TestIdNaming.buildTestId(prefix, actionName, "btn");
        String xpath = "//button[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By searchInput() {
        String testId = TestIdNaming.buildTestId(prefix, "globalSearch", "searchInput");
        String xpath = "//input[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By searchClearBtn() {
        String testId = TestIdNaming.buildTestId(prefix, "globalSearch", "clear");
        String xpath = "//button[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- Table Listing Standard Controls ---

    public By filterToggleBtn()    { return button("filterToggle"); }
    public By sortToggleBtn()      { return button("sortToggle"); }
    public By clearAllFiltersBtn() { return button("clearAll"); }
    public By applyFilterBtn()     { return button("applyFilter"); }

    // --- Dropdowns & Selects ---

    public By select(String fieldName) {
        String dropdownTestId = TestIdNaming.buildTestId(prefix, fieldName, "dropdown");
        String selectTestId = TestIdNaming.buildTestId(prefix, fieldName, "select");
        String inputTestId = TestIdNaming.buildTestId(prefix, fieldName, "input");
        String xpath = "//div[" + TestIdAttribute.xpathEquals(dropdownTestId) + "]//input | " +
                "//div[" + TestIdAttribute.xpathEquals(selectTestId) + "]//input | " +
                "//input[" + TestIdAttribute.xpathEquals(dropdownTestId) + "] | " +
                "//input[" + TestIdAttribute.xpathEquals(selectTestId) + "] | " +
                "//input[" + TestIdAttribute.xpathEquals(inputTestId) + "]";
        return By.xpath(xpath);
    }

    public By dropdown(String fieldName) {
        String dropdownTestId = TestIdNaming.buildTestId(prefix, fieldName, "dropdown");
        String selectTestId = TestIdNaming.buildTestId(prefix, fieldName, "select");
        String inputTestId = TestIdNaming.buildTestId(prefix, fieldName, "input");
        String xpath = "//*[" + TestIdAttribute.xpathEquals(dropdownTestId) + "] | " +
                "//*[" + TestIdAttribute.xpathEquals(selectTestId) + "] | " +
                "//*[" + TestIdAttribute.xpathEquals(inputTestId) + "]";
        return By.xpath(xpath);
    }

    public By selectAddNew(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName + "AddNew", "btn");
        String xpath = "//button[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- Radios & Checkboxes ---

    public By radio(String fieldName, String optionValue) {
        String combinedField = (optionValue != null && !optionValue.trim().isEmpty())
                ? fieldName + "__" + optionValue
                : fieldName;
        String testId = TestIdNaming.buildTestId(prefix, combinedField, "radio");
        String xpath = "//input[@type='radio' and " + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By checkbox(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "checkbox");
        String xpath = "//input[@type='checkbox' and " + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    // --- Table Headers & Cells ---

    public By cell(String colName) {
        String testId = TestIdNaming.buildTestId(prefix, colName, ""); // empty elementType
        String xpath = "//td[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By cell(String colName, int rowIndex) {
        String testId = TestIdNaming.buildTestId(prefix, colName, "");
        String xpath = "(//td[" + TestIdAttribute.xpathEquals(testId) + "])[" + rowIndex + "]";
        return By.xpath(xpath);
    }

    public By rowCell(int rowIndex, String colName) {
        String testId = TestIdNaming.buildTestId(prefix, colName, "");
        String xpath = "//table//tbody//tr[" + rowIndex + "]//td[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By header(String colName) {
        String testId = TestIdNaming.buildTestId(prefix, colName, "header");
        String xpath = "//th[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By tab(String tabName) {
        String testId = TestIdNaming.buildTestId(prefix, tabName, "tab");
        String xpath = "//button[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By switchControl(String fieldName) {
        String testId = TestIdNaming.buildTestId(prefix, fieldName, "switch");
        String xpath = "//input[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public By modal(String modalName) {
        String modalPrefix = TestIdNaming.buildModalPrefix(prefix, modalName);
        String xpath = "//div[" + TestIdAttribute.xpathEquals(modalPrefix) + "]";
        return By.xpath(xpath);
    }

    public By customElement(String tagName, String name, String elementType) {
        String testId = TestIdNaming.buildTestId(prefix, name, elementType);
        String xpath = "//" + tagName + "[" + TestIdAttribute.xpathEquals(testId) + "]";
        return By.xpath(xpath);
    }

    public static By breadcrumb(String name) {
        return By.xpath("//a[" + TestIdAttribute.xpathEquals(name + "_breadcrumb") + "]");
    }

    // --- Modal Scoping Scope Switcher ---

    public DynamicLocatorHelper forModal(String modalName) {
        return new DynamicLocatorHelper(TestIdNaming.buildModalPrefix(prefix, modalName));
    }

    // --- Direct WebElement lookups ---

    public WebElement findElement(By locator) {
        WebDriver driver = DriverManager.getDriver();
        if (driver == null) {
            throw new IllegalStateException("WebDriver is not initialized in current thread.");
        }
        return driver.findElement(locator);
    }

    public List<WebElement> findElements(By locator) {
        WebDriver driver = DriverManager.getDriver();
        if (driver == null) {
            throw new IllegalStateException("WebDriver is not initialized in current thread.");
        }
        return driver.findElements(locator);
    }

}
