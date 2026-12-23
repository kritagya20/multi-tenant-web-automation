package com.web.automation.database.storage;

import com.web.automation.core.config.SecretText;
import com.web.automation.utils.logger.LoggerUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hand-off of values between the steps of one suite run: a step that creates something stores its identity, a later step that works
 * on it reads it. One store per JVM, thread-safe, cleared at the end of the suite ({@code CoreSetup}). A test that is run alone has
 * no earlier step, so its value comes from its test-data JSON; in a suite the same field comes from here (resolution order R5.1).
 *
 * <p><b>Ownership.</b> Every value is owned by the test (script id and data case) that stored it. When that test starts again, the
 * values of its earlier run are removed first ({@link #beginOwner}). A producer that fails the second time therefore leaves
 * nothing behind, and a later consumer fails with "key not found" instead of reading the value of the earlier run.
 * Values stored outside a test method (setup code) have no owner and stay until the suite ends.</p>
 */
public class TestStore {

    private static final ConcurrentHashMap<String, String> VALUES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, List<String>> LISTS = new ConcurrentHashMap<>();
    // owner -> the keys (values and lists) it stored
    private static final ConcurrentHashMap<String, Set<String>> OWNED_KEYS = new ConcurrentHashMap<>();
    private static final ThreadLocal<String> CURRENT_OWNER = new ThreadLocal<>();

    private TestStore() {
    }

    // Starts a test: removes what the same owner stored in an earlier run, then marks this thread as that owner
    public static void beginOwner(String owner) {
        Set<String> previous = OWNED_KEYS.remove(owner);
        if (previous != null) {
            for (String key : previous) {
                VALUES.remove(key);
                LISTS.remove(key);
            }
        }
        CURRENT_OWNER.set(owner);
    }

    // Ends the test of this thread; later values have no owner
    public static void endOwner() {
        CURRENT_OWNER.remove();
    }

    public static void put(String key, String value) {
        VALUES.put(key, value);
        claim(key);
        LoggerUtils.debugger("Stored - " + key + " : " + value);
    }

    // The value; throws with the keys that do exist when it is missing
    public static String get(String key) {
        String value = VALUES.get(key);
        if (value == null) {
            throw new IllegalStateException("[TestStore] Key not found: '" + key + "'. Keys present: " + new TreeSet<>(VALUES.keySet())
                    + ". The step that stores it did not run, failed, or ran under another case name.");
        }
        LoggerUtils.info("Extracted " + key + " : " + shown(key, value));
        return value;
    }

    public static boolean has(String key) {
        return VALUES.containsKey(key);
    }

    // The value, or null when it is not stored (a normal answer for an optional value, so nothing is logged as a failure)
    public static String getOrNull(String key) {
        String value = VALUES.get(key);
        if (value != null) {
            LoggerUtils.info("Extracted " + key + " : " + shown(key, value));
        }
        return value;
    }

    // Forgets a key, so a later read cannot see a value left by an earlier test
    public static void remove(String key) {
        VALUES.remove(key);
    }

    public static void createList(String key, List<String> values) {
        LISTS.put(key, Collections.synchronizedList(new ArrayList<>(values)));
        claim(key);
        LoggerUtils.debugger("Stored list " + key + " : " + values);
    }

    // Same as createList; the name the API tests used
    public static void putList(String key, List<String> values) {
        createList(key, values);
    }

    public static void addToList(String key, String value) {
        LISTS.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<>())).add(value);
        claim(key);
        LoggerUtils.debugger("Added to list " + key + " : " + value);
    }

    public static List<String> getList(String key) {
        List<String> values = LISTS.get(key);
        if (values == null) {
            return Collections.emptyList();
        }
        LoggerUtils.info("Extracted list " + key + " : " + values);
        return values;
    }

    public static boolean hasList(String key) {
        return LISTS.containsKey(key);
    }

    // End of the suite: everything goes
    public static void clear() {
        VALUES.clear();
        LISTS.clear();
        OWNED_KEYS.clear();
        CURRENT_OWNER.remove();
        LoggerUtils.info("TestStore cleared");
    }

    private static void claim(String key) {
        String owner = CURRENT_OWNER.get();
        if (owner != null) {
            OWNED_KEYS.computeIfAbsent(owner, o -> ConcurrentHashMap.newKeySet()).add(key);
        }
    }

    // Values stored under secret-looking keys are masked in logs; the stored value itself is unchanged
    private static String shown(String key, String value) {
        return SecretText.isSecretName(lastSegment(key)) ? SecretText.maskValue(lastSegment(key), value) : value;
    }

    private static String lastSegment(String key) {
        int dot = key.lastIndexOf('.');
        return dot < 0 ? key : key.substring(dot + 1);
    }
}
