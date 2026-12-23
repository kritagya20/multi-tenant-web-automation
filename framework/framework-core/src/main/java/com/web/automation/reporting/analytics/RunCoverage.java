package com.web.automation.reporting.analytics;

import com.web.automation.reporting.json.models.RunModel;
import com.web.automation.reporting.json.models.TestModel;
import com.web.automation.utils.logger.HtmlEscaper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How much of a suite really ran: executed (passed or failed), skipped, unknown and excluded by a run filter, with the
 * excluded tests grouped by the filter that removed them. One line says it ({@link #line()}); the names stay in a collapsed block
 * ({@link #detailsHtml()}) and in the run JSON, so a filtered run is visible without listing every excluded test.
 */
public final class RunCoverage {

    // "category mismatch. Expected: X, Found: Y" and "Tags mismatch. Runtime: [a, b], Test: [..]"
    private static final Pattern REASON = Pattern.compile("^\\s*(\\w+) mismatch\\.\\s*(?:Expected|Runtime):\\s*(.*?)(?:,\\s*(?:Found|Test):.*)?$",
            Pattern.CASE_INSENSITIVE);

    private int registered;
    private int passed;
    private int failed;
    private int skipped;
    private int unknown;
    private int excluded;
    private final Map<String, List<String>> excludedByFilter = new TreeMap<>();

    // The coverage of a finished or running run held in memory
    public static RunCoverage of(RunModel run) {
        RunCoverage coverage = new RunCoverage();
        List<TestModel> tests;
        synchronized (run.tests) {
            tests = new ArrayList<>(run.tests);
        }
        for (TestModel test : tests) {
            String status = test.eligible ? test.status : "EXCLUDED";
            coverage.add(test.name == null ? test.testId : test.name, status, test.exclusionReasons);
        }
        return coverage;
    }

    // Counts one test. Status is PASSED, FAILED, SKIPPED, EXCLUDED, or anything else (counted as unknown).
    public void add(String name, String status, Iterable<String> exclusionReasons) {
        registered++;
        String s = status == null ? "" : status.toUpperCase(Locale.ROOT);
        switch (s) {
            case "PASSED" -> passed++;
            case "FAILED" -> failed++;
            case "SKIPPED" -> skipped++;
            case "EXCLUDED" -> {
                excluded++;
                String filter = "run filter";
                if (exclusionReasons != null) {
                    for (String reason : exclusionReasons) {
                        filter = reasonKey(reason);
                        break;
                    }
                }
                excludedByFilter.computeIfAbsent(filter, k -> new ArrayList<>()).add(name == null ? "unnamed" : name);
            }
            default -> unknown++;
        }
    }

    public int registered() {
        return registered;
    }

    // Tests that really ran to a verdict
    public int executed() {
        return passed + failed;
    }

    public int excluded() {
        return excluded;
    }

    // "tags=cart" for "Tags mismatch. Runtime: [cart], Test: [positive, smoke]"; the original text when it has another shape
    static String reasonKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "run filter";
        }
        Matcher m = REASON.matcher(raw);
        if (!m.matches()) {
            return raw.trim();
        }
        String name = m.group(1).toLowerCase(Locale.ROOT);
        if (name.equals("role")) {
            name = "roles";
        }
        String value = m.group(2).trim();
        if (value.startsWith("[") && value.endsWith("]")) {
            value = value.substring(1, value.length() - 1);
        }
        return name + "=" + value.replaceAll("\\s*,\\s*", ",");
    }

    // One sentence: "Executed 21 of 58 tests (36%); excluded 37 by run filter tags=cart; skipped 0."
    public String line() {
        StringBuilder sb = new StringBuilder("Executed ").append(executed()).append(" of ").append(registered).append(" tests");
        if (registered > 0) {
            sb.append(" (").append(Math.round(executed() * 100.0 / registered)).append("%)");
        }
        if (excluded > 0) {
            sb.append("; excluded ").append(excluded).append(" by run filter ");
            boolean first = true;
            for (Map.Entry<String, List<String>> e : excludedByFilter.entrySet()) {
                sb.append(first ? "" : ", ").append(e.getKey());
                if (excludedByFilter.size() > 1) {
                    sb.append(" (").append(e.getValue().size()).append(")");
                }
                first = false;
            }
        }
        if (skipped > 0) {
            sb.append("; skipped ").append(skipped);
        }
        if (unknown > 0) {
            sb.append("; outcome not recorded ").append(unknown);
        }
        return sb.append('.').toString();
    }

    // A collapsed block with the excluded test names grouped by filter; empty when nothing was excluded
    public String detailsHtml() {
        if (excluded == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder("<details><summary>").append(excluded).append(" excluded tests</summary>");
        for (Map.Entry<String, List<String>> e : excludedByFilter.entrySet()) {
            sb.append("<div><b>").append(HtmlEscaper.escape(e.getKey())).append("</b> (").append(e.getValue().size()).append(")<ul>");
            for (String name : e.getValue()) {
                sb.append("<li>").append(HtmlEscaper.escape(name)).append("</li>");
            }
            sb.append("</ul></div>");
        }
        return sb.append("</details>").toString();
    }

    // The banner shown at the top of insights.html; empty when everything registered ran or ended in a recorded outcome
    public String bannerHtml() {
        if (excluded == 0 && unknown == 0) {
            return "";
        }
        return "<div style='background:var(--warn-bg);border:1px solid var(--accent-amber);border-radius:12px;padding:14px 20px;"
                + "margin-bottom:24px;'><div style='font-size:12px;font-weight:800;color:var(--accent-amber);text-transform:uppercase;letter-spacing:0.5px;'>"
                + "Coverage of this run</div><div style='font-size:13px;color:var(--text-primary);margin-top:4px;'>" + HtmlEscaper.escape(line())
                + "</div><div style='font-size:12px;color:var(--text-secondary);margin-top:6px;'>The pass rate below counts executed tests only.</div></div>";
    }
}
