package com.web.automation.ui.datetime;

import com.web.automation.ui.actions.ElementActions;
import com.web.automation.ui.actions.ElementStateQueries;
import com.web.automation.ui.browser.BrowserActions;
import com.web.automation.ui.wait.WaitFactory;
import com.web.automation.ui.wait.WaitType;
import com.web.automation.utils.datetime.DateTimeUtils;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.Assert;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Selects dates in the react-multi-date-picker calendar used by the apps (single date, range, month and year).
 * Moved out of DateTimeUtils so the date arithmetic stays in framework-core without a Selenium dependency.
 */
public final class DatePickerActions {

    private DatePickerActions() {
    }
    public static void selectDateRangeFromCalender(WebElement input,String from, String to) {

        WaitFactory.waitFor(input, WaitType.CLICKABLE);
        ElementActions.clickBtn(input, "Date");

        BrowserActions.waitForPageReady();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy");
        LocalDate fromDate = LocalDate.parse(from, formatter);
        LocalDate toDate = LocalDate.parse(to, formatter);

        if (fromDate.isAfter(toDate)) {
            LocalDate temp = fromDate;
            fromDate = toDate;
            toDate = temp;
        }

        String fMonth = fromDate.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String fYear = String.valueOf(fromDate.getYear());
        int fDay = fromDate.getDayOfMonth();

        String tMonth = toDate.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String tYear = String.valueOf(toDate.getYear());
        int tDay = toDate.getDayOfMonth();

        int safety = 0;
        int fromPanelIndex;

        while (true) {
            String leftMonth = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[2]/span)[1]")).trim();
            String leftYear = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[2]/span)[2]")).trim();
            String rightMonth = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[3]/span)[1]")).trim();
            String rightYear = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[3]/span)[2]")).trim();

            if (leftMonth.equals(fMonth) && leftYear.equals(fYear)) {
                fromPanelIndex = 1;
                break;
            }
            if (rightMonth.equals(fMonth) && rightYear.equals(fYear)) {
                fromPanelIndex = 2;
                break;
            }

            YearMonth fromYM = YearMonth.of(fromDate.getYear(), fromDate.getMonth());
            YearMonth leftYM = YearMonth.parse(leftMonth + " " + leftYear,
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));

            if (fromYM.isBefore(leftYM)) {
                ElementActions.clickElement(left);
            } else {
                ElementActions.clickElement(right);
            }

            if (++safety > 50) {
                // the target month never came into view: fail instead of clicking the arrows forever
                throw new IllegalStateException("Date picker: target month not reached after 50 moves");
            }
        }

        String fromDayOfWeek = fromDate.getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String fromAria = "Choose " + fromDayOfWeek + " " + fMonth + " "
                + String.format("%02d", fDay) + " of " + fYear;

        By fromLocator = By.xpath(
                "(//div[contains(@class,'rmdp-day-picker')]/div[" + fromPanelIndex + "]" +
                        "//div[@aria-label='" + fromAria + "'])"
        );

        WaitFactory.waitFor(fromLocator, WaitType.CLICKABLE);
        ElementActions.clickElement(fromLocator);

        boolean sameMonthYear = fromDate.getMonth().equals(toDate.getMonth())
                && fromDate.getYear() == toDate.getYear();

        if (sameMonthYear) {
            String toDayOfWeek = toDate.getDayOfWeek()
                    .getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            String toAria = "Choose " + toDayOfWeek + " " + tMonth + " "
                    + String.format("%02d", tDay) + " of " + tYear;

            By toLocator = By.xpath(
                    "(//div[contains(@class,'rmdp-day-picker')]/div[" + fromPanelIndex + "]" +
                            "//div[@aria-label='" + toAria + "'])"
            );

            WaitFactory.waitFor(toLocator, WaitType.CLICKABLE);
            ElementActions.clickElement(toLocator);

            LoggerUtils.info("Date Selected From Calender : " + from + " - " + to);

            return;
        }

        safety = 0;
        int toPanelIndex;

        while (true) {
            String leftMonth = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[2]/span)[1]")).trim();
            String leftYear = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[2]/span)[2]")).trim();
            String rightMonth = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[3]/span)[1]")).trim();
            String rightYear = ElementStateQueries.getText(
                    By.xpath("((//div[@class='rmdp-header-values'])[3]/span)[2]")).trim();

            if (leftMonth.equals(tMonth) && leftYear.equals(tYear)) {
                toPanelIndex = 1;
                break;
            }
            if (rightMonth.equals(tMonth) && rightYear.equals(tYear)) {
                toPanelIndex = 2;
                break;
            }

            YearMonth toYM = YearMonth.of(toDate.getYear(), toDate.getMonth());
            YearMonth leftYM = YearMonth.parse(leftMonth + " " + leftYear,
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));

            if (toYM.isBefore(leftYM)) {
                ElementActions.clickElement(left);
            } else {
                ElementActions.clickElement(right);
            }

            if (++safety > 50) {
                // the target month never came into view: fail instead of clicking the arrows forever
                throw new IllegalStateException("Date picker: target month not reached after 50 moves");
            }
        }

        String toDayOfWeek = toDate.getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String toAria = "Choose " + toDayOfWeek + " " + tMonth + " "
                + String.format("%02d", tDay) + " of " + tYear;

        By toLocator = By.xpath(
                "(//div[contains(@class,'rmdp-day-picker')]/div[" + toPanelIndex + "]" +
                        "//div[@aria-label='" + toAria + "'])"
        );

        WaitFactory.waitFor(toLocator, WaitType.CLICKABLE);
        ElementActions.clickElement(toLocator);
        LoggerUtils.info("Date Selected From Calender : " + from + " - " + to);
    }

    public static void selectDateFromCalendar(WebElement input,String date) {

        WaitFactory.waitFor(input, WaitType.CLICKABLE);
        ElementActions.clickBtn(input, "Date");

        BrowserActions.waitForPageReady();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy");
        LocalDate targetDate = LocalDate.parse(date, formatter);

        String month = targetDate.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String year = String.valueOf(targetDate.getYear());
        int day = targetDate.getDayOfMonth();

        int safety = 0;

        while (true) {

            String currentMonth = ElementStateQueries.getText(
                    By.xpath("(//div[@class='rmdp-header-values']/span)[1]")
            ).trim();

            String currentYear = ElementStateQueries.getText(
                    By.xpath("(//div[@class='rmdp-header-values']/span)[2]")
            ).trim();

            if (currentMonth.equals(month) && currentYear.equals(year)) {
                break;
            }

            YearMonth targetYM = YearMonth.of(targetDate.getYear(), targetDate.getMonth());
            YearMonth currentYM = YearMonth.parse(currentMonth + " " + currentYear,
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));

            if (targetYM.isBefore(currentYM)) {
                ElementActions.clickElement(left);  // previous arrow
            } else {
                ElementActions.clickElement(right); // next arrow
            }

            if (++safety > 50) {
                LoggerUtils.error("Unable to navigate to target month/year");
                break;
            }
        }

        String dayOfWeek = targetDate.getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        String ariaLabel = "Choose " + dayOfWeek + " " + month + " "
                + String.format("%02d", day) + " of " + year;

        By dateLocator = By.xpath("//div[@aria-label='" + ariaLabel + "']");

        WaitFactory.waitFor(dateLocator, WaitType.CLICKABLE);
        ElementActions.clickElement(dateLocator);

        LoggerUtils.info("Date Selected From Calendar: " + date);
    }


    public static void selectMonthAndYearFromCalendar(WebElement input,String month, String year) {

        WaitFactory.waitFor(input, WaitType.CLICKABLE);
        ElementActions.clickBtn(input, "Date");

        BrowserActions.waitForPageReady();

        int targetYear = Integer.parseInt(year);

        String targetMonth = Month.of(Integer.parseInt(month))
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        By currentYearLocator =
                By.xpath("(//div[@class='rmdp-header-values']/span)[2]");

        int safety = 0;

        while (true) {

            String displayedYear =
                    ElementStateQueries.getText(currentYearLocator).trim();

            int currentYear = Integer.parseInt(displayedYear);

            if (currentYear == targetYear) {
                break;
            }

            if (targetYear < currentYear) {
                ElementActions.clickElement(left);
            } else {
                ElementActions.clickElement(right);
            }

            if (++safety > 50) {
                throw new IllegalStateException("Date picker: target year " + year + " not reached after 50 moves");
            }
        }

        By monthLocator = By.xpath(
                "//div[contains(@class,'rmdp-month-picker')]//div[@aria-label='Select "
                        + targetMonth + " of " + targetYear + "']"
        );

        WaitFactory.waitFor(monthLocator, WaitType.CLICKABLE);
        ElementActions.clickElement(monthLocator);

        LoggerUtils.info("Month and Year Selected From Calendar : "
                + targetMonth + " - " + targetYear);
    }

    public static By date_btn = By.xpath("//input[@name='date_picker']");

    public static By left = By.xpath("//button[contains(@class,'rmdp-left')]");

    public static By right = By.xpath("//button[contains(@class,'rmdp-right')]");
}
