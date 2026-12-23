package com.web.automation.utils.datetime;

import com.web.automation.utils.logger.LoggerUtils;
import org.testng.Assert;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.*;

public class DateTimeUtils {

    // ===== BASE FORMATTER METHODS — all formatting flows through these =====

    private static final DateTimeFormatter STANDARD_DB_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DateTimeUtils() {
    }

    // Builds a case-insensitive formatter for the given pattern using English locale
    private static DateTimeFormatter buildFormatter(String pattern) {
        return new DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH);
    }

    // Formats a LocalDate using the given pattern string
    private static String formatDate(LocalDate date, String pattern) {
        return date.format(buildFormatter(pattern));
    }

    // Formats a LocalDateTime using the given pattern string
    private static String formatDateTime(LocalDateTime dateTime, String pattern) {
        return dateTime.format(buildFormatter(pattern));
    }

    // Formats a ZonedDateTime using the given pattern, with AM/PM lowercased
    private static String formatZonedDateTime(ZonedDateTime zdt, String pattern) {
        return zdt.format(buildFormatter(pattern))
                .replace("AM", "am")
                .replace("PM", "pm");
    }

    // Offsets current time by given minutes and formats with given pattern
    private static String offsetCurrentTime(int minutes, boolean future, String timeFormat) {
        try {
            LocalTime result = future
                    ? LocalTime.now().plusMinutes(minutes)
                    : LocalTime.now().minusMinutes(minutes);
            return result.format(buildFormatter(timeFormat));
        } catch (IllegalArgumentException e) {
            LoggerUtils.error("Invalid time format: " + timeFormat, e);
            return "00:00";
        }
    }

    // ===== SUPPORTED FORMATS FOR FLEXIBLE PARSING =====

    private static final List<DateTimeFormatter> SUPPORTED_FORMATS = Arrays.asList(
            buildFormatter("dd MMM yyyy , h:mm a"),
            buildFormatter("dd MMM yyyy , hh:mm a"),
            buildFormatter("dd MMM yyyy, h:mm a"),
            buildFormatter("dd MMM yyyy h:mm a"),
            buildFormatter("dd-MM-yyyy HH:mm"),
            buildFormatter("dd/MM/yyyy HH:mm"),
            buildFormatter("yyyy-MM-dd HH:mm"),
            buildFormatter("yyyy/MM/dd HH:mm"),
            buildFormatter("dd-MM-yyyy h:mm a"),
            buildFormatter("dd/MM/yyyy h:mm a"),
            buildFormatter("dd MMM yyyy HH:mm"),
            buildFormatter("MMM dd yyyy HH:mm"),
            buildFormatter("dd MMM yyyy h:mm:ss a"),
            buildFormatter("dd MMM yyyy hh:mm:ss a"),
            buildFormatter("dd-MMM-yyyy h:mm a"),
            buildFormatter("dd-MMM-yyyy hh:mm a"),
            buildFormatter("dd-MMM-yyyy HH:mm"),
            buildFormatter("dd-MMM-yyyy h:mm:ss a"),
            buildFormatter("dd-MMM-yyyy hh:mm:ss a"),
            buildFormatter("MMM dd, yyyy h:mm a"),
            buildFormatter("MMM dd, yyyy hh:mm a"),
            buildFormatter("MMMM dd yyyy h:mm a"),
            buildFormatter("MMMM dd yyyy hh:mm a"),
            buildFormatter("MMMM dd yyyy HH:mm"),
            buildFormatter("dd-MM-yyyy hh:mm a"),
            buildFormatter("dd/MM/yyyy hh:mm a"),
            buildFormatter("MM-dd-yyyy HH:mm"),
            buildFormatter("MM/dd/yyyy HH:mm"),
            buildFormatter("MM-dd-yyyy h:mm a"),
            buildFormatter("MM/dd/yyyy h:mm a"),
            buildFormatter("MM-dd-yyyy hh:mm a"),
            buildFormatter("MM/dd/yyyy hh:mm a"),
            buildFormatter("dd-MM-yyyy"),
            buildFormatter("dd/MM/yyyy"),
            buildFormatter("MM-dd-yyyy"),
            buildFormatter("MM/dd/yyyy"),
            buildFormatter("yyyy-MM-dd"),
            buildFormatter("yyyy/MM/dd"),
            buildFormatter("dd.MM.yyyy"),
            buildFormatter("dd.MM.yyyy HH:mm"),
            buildFormatter("dd.MM.yyyy h:mm a"),
            buildFormatter("dd.MM.yyyy hh:mm a"),
            buildFormatter("dd-MM-yyyy HH:mm:ss"),
            buildFormatter("dd/MM/yyyy HH:mm:ss"),
            buildFormatter("yyyy-MM-dd HH:mm:ss"),
            buildFormatter("yyyy/MM/dd HH:mm:ss"),
            buildFormatter("dd-MM-yyyy hh:mm:ss a"),
            buildFormatter("dd/MM/yyyy hh:mm:ss a"),
            buildFormatter("yyyy-MM-dd hh:mm:ss a"),
            buildFormatter("yyyy-MM-dd HH:mm:ss.SSSSSS"),
            buildFormatter("HH:mm"),
            buildFormatter("HH:mm:ss"),
            buildFormatter("h:mm a"),
            buildFormatter("hh:mm a"),
            buildFormatter("h:mm:ss a"),
            buildFormatter("hh:mm:ss a"),
            buildFormatter("MM/yyyy"),
            DateTimeFormatter.ISO_DATE_TIME,
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.RFC_1123_DATE_TIME
    );

    // ===== DATE METHODS =====

    // Returns today's date in dd-MM-yyyy format
    public static String getTodayDate() {
        try {
            return formatDate(LocalDate.now(), "dd-MM-yyyy");
        } catch (Exception e) {
            LoggerUtils.error("Error getting today's date: " + e.getMessage(), e);
            return "";
        }
    }

    // Return today's date with specified format
    public static String getTodayDate(String format){
        try {
            return formatDate(LocalDate.now(), format);
        } catch (Exception e) {
            LoggerUtils.error("Error getting today's date: " + e.getMessage(), e);
            return "";
        }
    }

    // Returns a future date offset by given days in dd-MM-yyyy format
    public static String getFutureDate(int daysFromNow) {
        try {
            return formatDate(LocalDate.now().plusDays(daysFromNow), "dd-MM-yyyy");
        } catch (Exception e) {
            LoggerUtils.error("Error generating future date: " + e.getMessage(), e);
            return "";
        }
    }

    // Returns a future date offset by given days in specified format
    public static String getFutureDate(int daysFromNow,String format) {
        try {
            return formatDate(LocalDate.now().plusDays(daysFromNow), format);
        } catch (Exception e) {
            LoggerUtils.error("Error generating future date: " + e.getMessage(), e);
            return "";
        }
    }

    // Returns a past date offset by given days in dd-MM-yyyy format
    public static String getPastDate(int daysAgo) {
        try {
            return formatDate(LocalDate.now().minusDays(daysAgo), "dd-MM-yyyy");
        } catch (Exception e) {
            LoggerUtils.error("Error generating past date: " + e.getMessage(), e);
            return "";
        }
    }

    // ===== DATETIME METHODS =====

    // Returns a future datetime offset by given days in the specified format
    public static String getFutureDateAndTime(int daysToAdd, String format) {
        try {
            if (format == null || format.trim().isEmpty()) format = "MM-dd-yyyy HH:mm";
            return formatDateTime(LocalDateTime.now().plusDays(daysToAdd), format);
        } catch (Exception e) {
            LoggerUtils.error("Error generating future datetime with format: " + e.getMessage(), e);
            return "";
        }
    }

    // Returns the current time in IST formatted as dd MMM yyyy , h:mm am/pm
    public static String currentTimeIST() {
        try {
            return formatZonedDateTime(
                    ZonedDateTime.now(ZoneId.of("Asia/Kolkata")),
                    "dd MMM yyyy , h:mm a"
            );
        } catch (Exception e) {
            LoggerUtils.error("Error fetching current IST time: " + e.getMessage(), e);
            return "";
        }
    }

    // Returns the current time in UTC formatted as dd MMM yyyy , h:mm am/pm
    public static String currentTimeUTC() {
        try {
            return formatZonedDateTime(
                    ZonedDateTime.now(ZoneId.of("UTC")),
                    "dd MMM yyyy , h:mm a"
            );
        } catch (Exception e) {
            LoggerUtils.error("Error fetching current UTC time: " + e.getMessage(), e);
            return "";
        }
    }

    // ===== TIME OFFSET METHODS =====

    // Returns the time 60 minutes in the future in HH:mm format
    public static String getFutureTimeFromCurrentTime() {
        return getFutureTimeFromCurrentTime("60", "HH:mm");
    }

    // Returns the time offset forward by given minutes in the specified format
    public static String getFutureTimeFromCurrentTime(String minuteOffset, String timeFormat) {
        try {
            return offsetCurrentTime(Integer.parseInt(minuteOffset), true, timeFormat);
        } catch (NumberFormatException e) {
            LoggerUtils.error("Invalid minute offset: " + minuteOffset, e);
            return "00:00";
        }
    }

    // Returns the time 60 minutes in the past in HH:mm format
    public static String getPastTimeFromCurrentTime() {
        return getPastTimeFromCurrentTime("60", "HH:mm");
    }

    // Returns the time offset backward by given minutes in the specified format
    public static String getPastTimeFromCurrentTime(String minuteOffset, String timeFormat) {
        try {
            return offsetCurrentTime(Integer.parseInt(minuteOffset), false, timeFormat);
        } catch (NumberFormatException e) {
            LoggerUtils.error("Invalid minute offset: " + minuteOffset, e);
            return "00:00";
        }
    }

    // ===== ASSERTION AND PARSING =====

    // Asserts that two datetime strings are within the given tolerance in minutes
    public static void timeComparisonTimeWithinTolerance(String expected, String actual, int toleranceMinutes) {
        try {
            long diffMinutes = Math.abs(Duration.between(
                    parseFlexibleDateTime(expected),
                    parseFlexibleDateTime(actual)
            ).toMinutes());

            if (diffMinutes > toleranceMinutes) {
                Assert.fail("Date Mismatch"
                        + " | Difference = " + diffMinutes + " mins"
                        + " | Allowed = " + toleranceMinutes + " mins"
                        + " | Expected = " + expected
                        + " | Actual = " + actual);
            } else {
                LoggerUtils.info("Time comparison passed: diff=" + diffMinutes + " mins (allowed=" + toleranceMinutes + ")");
            }
        } catch (Exception e) {
            LoggerUtils.error("Date time parsing failed", e);
        }
    }

    // Parses a datetime string by trying all supported formats until one succeeds
    public static LocalDateTime parseFlexibleDateTime(String input) {
        input = input.trim();
        for (DateTimeFormatter formatter : SUPPORTED_FORMATS) {
            try {
                return LocalDateTime.parse(input, formatter);
            } catch (Exception ignored) {}
        }
        throw new IllegalArgumentException("Unsupported date/time format: " + input);
    }


    public static String normalizeDateTime(String inputDateTime) {

        LoggerUtils.debugger("Attempting to normalize date/time: " + inputDateTime);

        if (inputDateTime == null || inputDateTime.trim().isEmpty()) {
            LoggerUtils.debugger("Input date/time is null or empty");
            throw new IllegalArgumentException(
                    "Input date/time cannot be null or empty");
        }

        String input = inputDateTime.trim();

        DateTimeFormatter outputFormatter = STANDARD_DB_FORMAT;

        for (SupportedDateTimeFormat format : SupportedDateTimeFormat.values()) {

            try {

                String normalizedValue;

                switch (format.getType()) {

                    case LOCAL_DATE_TIME:
                        normalizedValue = LocalDateTime.parse(
                                        input,
                                        buildFormatter(format.getPattern()))
                                .format(outputFormatter);
                        break;

                    case LOCAL_DATE:
                        normalizedValue = LocalDate.parse(
                                        input,
                                        buildFormatter(format.getPattern()))
                                .atStartOfDay()
                                .format(outputFormatter);
                        break;

                    case LOCAL_TIME:
                        normalizedValue = LocalDate.now()
                                .atTime(
                                        LocalTime.parse(
                                                input,
                                                buildFormatter(format.getPattern())))
                                .format(outputFormatter);
                        break;

                    case ISO_LOCAL_DATE_TIME:
                        normalizedValue = LocalDateTime.parse(
                                        input,
                                        DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                                .format(outputFormatter);
                        break;

                    case ISO_OFFSET_DATE_TIME:
                        normalizedValue = OffsetDateTime.parse(
                                        input,
                                        DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                                .toLocalDateTime()
                                .format(outputFormatter);
                        break;


                    case RFC_1123:
                        return ZonedDateTime.parse(
                                        input,
                                        DateTimeFormatter.RFC_1123_DATE_TIME)
                                .toLocalDateTime()
                                .format(outputFormatter);


                    case ISO_ZONED_DATE_TIME:
                        normalizedValue = ZonedDateTime.parse(
                                        input,
                                        DateTimeFormatter.ISO_ZONED_DATE_TIME)
                                .toLocalDateTime()
                                .format(outputFormatter);
                        break;


                    default:
                        continue;
                }
                LoggerUtils.debugger(
                        "Successfully normalized [" + inputDateTime +
                                "] using format [" + format.name() +
                                "] => [" + normalizedValue + "]");

                return normalizedValue;

            } catch (Exception ignored) {
                LoggerUtils.debugger(
                        "Input did not match format: " + format.name());
            }
        }

        LoggerUtils.debugger(
                "Unsupported date/time format encountered: " + inputDateTime);

        throw new IllegalArgumentException(
                "Unsupported date/time format: " + inputDateTime);
    }

    public static boolean compareDateTimeWithTolerance(
            String expectedDateTime,
            String actualDateTime,
            long allowedOffsetSeconds) {

        LoggerUtils.debugger(
                "Comparing date-times. Expected=[" + expectedDateTime +
                        "], Actual=[" + actualDateTime +
                        "], Allowed Offset=[" + allowedOffsetSeconds + " seconds]");

        String normalizedExpected = normalizeDateTime(expectedDateTime);
        String normalizedActual = normalizeDateTime(actualDateTime);

        LoggerUtils.debugger(
                "Normalized Expected=[" + normalizedExpected +
                        "], Normalized Actual=[" + normalizedActual + "]");

        LocalDateTime expected =
                LocalDateTime.parse(normalizedExpected, STANDARD_DB_FORMAT);

        LocalDateTime actual =
                LocalDateTime.parse(normalizedActual, STANDARD_DB_FORMAT);

        long differenceInSeconds =
                Math.abs(Duration.between(expected, actual).getSeconds());

        boolean result = differenceInSeconds <= allowedOffsetSeconds;

        LoggerUtils.debugger(
                "Difference=[" + differenceInSeconds +
                        " seconds], Allowed=[" + allowedOffsetSeconds +
                        " seconds], Result=[" + result + "]");

        return result;
    }
    public static String convertToUTC(
            String inputDateTime,
            String sourceTimeZone) {

        return convertToUTC(
                inputDateTime,
                sourceTimeZone,
                null);
    }
    public static String convertToUTC(
            String inputDateTime,
            String sourceTimeZone,
            String returnType) {

        LoggerUtils.debugger(
                "Converting to UTC. Input=[" + inputDateTime +
                        "], Source Zone=[" + sourceTimeZone + "]");

        String normalizedDateTime =
                normalizeDateTime(inputDateTime);

        LocalDateTime localDateTime =
                LocalDateTime.parse(
                        normalizedDateTime,
                        STANDARD_DB_FORMAT);

        ZonedDateTime utcDateTime =
                localDateTime
                        .atZone(ZoneId.of(sourceTimeZone))
                        .withZoneSameInstant(ZoneOffset.UTC);

        if (returnType == null) {
            return utcDateTime.toLocalDateTime()
                    .format(STANDARD_DB_FORMAT);
        }

        switch (returnType.toLowerCase()) {

            case "date":
                return utcDateTime.toLocalDate()
                        .toString();

            case "time":
                return utcDateTime.toLocalTime()
                        .format(DateTimeFormatter.ofPattern("HH:mm:ss"));

            default:
                return utcDateTime.toLocalDateTime()
                        .format(STANDARD_DB_FORMAT);
        }
    }

}
