package com.web.automation.utils;

import com.web.automation.utils.logger.LoggerUtils;
import org.apache.commons.lang3.RandomStringUtils;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Fresh values for test data: a test asks for one where its JSON says {@code null}. */
public final class TestDataFactory {

    private TestDataFactory() {
    }

    // A random string of letters of the given length
    public static String randomString(int length) {
        String value = RandomStringUtils.randomAlphabetic(length);
        LoggerUtils.debugger("Generated random string: " + value);
        return value;
    }

    // A unique name of letters only (prefix plus random letters), for forms that reject digits and symbols in names
    public static String randomName(String prefix, int length) {
        String alphaOnly = ((prefix == null ? "" : prefix) + randomString(Math.max(1, length))).replaceAll("[^A-Za-z]", "");
        String name = alphaOnly.isEmpty() ? randomString(Math.max(1, length)) : alphaOnly;
        LoggerUtils.debugger("Generated name: " + name);
        return name;
    }

    public static String randomName(String prefix) {
        return randomName(prefix, 6);
    }

    // A random string of digits of the given length
    public static String randomNumericString(int length) {
        String value = RandomStringUtils.randomNumeric(length);
        LoggerUtils.debugger("Generated numeric string: " + value);
        return value;
    }

    // A random string of letters and digits of the given length
    public static String randomAlphanumeric(int length) {
        String value = RandomStringUtils.randomAlphanumeric(length);
        LoggerUtils.debugger("Generated alphanumeric string: " + value);
        return value;
    }

    // A random int from 0 (inclusive) to bound (exclusive)
    public static int randomInt(int bound) {
        return ThreadLocalRandom.current().nextInt(bound);
    }

    // A random int from min (inclusive) to max (exclusive)
    public static int randomIntInRange(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max);
    }

    // A unique address on the reserved example.com domain, so a test never mails a real inbox
    public static String randomEmail() {
        return ("test." + randomAlphanumeric(10) + "@example.com").toLowerCase(Locale.ROOT);
    }
}
