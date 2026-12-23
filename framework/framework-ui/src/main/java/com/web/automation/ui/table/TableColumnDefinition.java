package com.web.automation.ui.table;
import org.openqa.selenium.WebElement;

/**
 * @param header      Column header text exactly as shown in the UI - used as the key in logs and assertions
 * @param cellElement The WebElement pointing to the cell - populated via PageFactory in the TableData class
 */
// Represents a single column: its display header and the WebElement for its cell.
public record TableColumnDefinition(String header, WebElement cellElement) {
    public static TableColumnDefinition of(String header, WebElement cellElement) {
        return new TableColumnDefinition(header, cellElement);
    }
}