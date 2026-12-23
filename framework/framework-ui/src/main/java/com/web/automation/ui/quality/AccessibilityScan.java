package com.web.automation.ui.quality;

import com.deque.html.axecore.results.CheckedNode;
import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.results.Rule;
import com.deque.html.axecore.selenium.AxeBuilder;
import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigException;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.ui.driver.DriverManager;
import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Runs the axe-core accessibility rules in the current page, as it is now: scan after bringing the page into the
 * state to judge (a section in view, a dialog open), not only after load. Automated rules find part of the WCAG
 * problems, never all; keyboard behaviour needs its own tests.
 *
 * <p>Configuration ({@code framework.yml} defaults, overridden per app): {@code framework.quality.a11y.tags} (rule
 * tags), {@code framework.quality.a11y.failOn} (lowest failing impact) and
 * {@code framework.quality.a11y.allow.<rule-id>: "<defect>"} for a known violation, named after its defect.</p>
 */
public final class AccessibilityScan {

    public static final String TAGS_KEY = "framework.quality.a11y.tags";
    public static final String FAIL_ON_KEY = "framework.quality.a11y.failOn";
    public static final String ALLOW_PREFIX = "framework.quality.a11y.allow.";

    /** axe-core impacts, lowest first. */
    static final List<String> IMPACTS = List.of("minor", "moderate", "serious", "critical");

    private static final int MAX_TARGETS = 5;

    private AccessibilityScan() {
    }

    /**
     * One violated rule: its id, impact, what it asks for, where to read more, the elements that break it, and axe's
     * explanation for the first of them (for contrast: the measured ratio and colours).
     */
    public record Finding(String rule, String impact, String help, String helpUrl, List<String> targets, String firstDetail) {

        public String describe() {
            List<String> shown = targets.size() > MAX_TARGETS ? targets.subList(0, MAX_TARGETS) : targets;
            return "[" + impact + "] " + rule + ": " + help + " (" + targets.size() + " element"
                    + (targets.size() == 1 ? "" : "s") + ": " + String.join(", ", shown)
                    + (targets.size() > MAX_TARGETS ? ", ..." : "") + ") " + helpUrl
                    + (firstDetail == null || firstDetail.isBlank() ? "" : System.lineSeparator() + "    first: " + firstDetail.replaceAll("\\s+", " ").trim());
        }
    }

    /**
     * The violations in the page, or only inside the given CSS selectors. Fails when axe itself fails to run, because
     * a scan that did not run must not read as a clean page.
     */
    public static List<Finding> scan(String... includeSelectors) {
        AxeBuilder axe = new AxeBuilder().withTags(tags(RunContextHolder.current().config()));
        for (String selector : includeSelectors) {
            axe.include(selector);
        }
        Results results = axe.analyze(DriverManager.getDriver());
        if (results.isErrored()) {
            throw new IllegalStateException("Accessibility scan did not run: " + results.getErrorMessage());
        }
        List<Finding> findings = new ArrayList<>();
        for (Rule rule : results.getViolations()) {
            List<String> targets = new ArrayList<>();
            for (CheckedNode node : rule.getNodes()) {
                targets.add(String.valueOf(node.getTarget()));
            }
            String firstDetail = rule.getNodes().isEmpty() ? null : rule.getNodes().get(0).getFailureSummary();
            findings.add(new Finding(rule.getId(), rule.getImpact() == null ? "minor" : rule.getImpact(), rule.getHelp(),
                    rule.getHelpUrl(), targets, firstDetail));
        }
        return findings;
    }

    /**
     * Scans and fails on every violation at or above the configured impact that is not allowed. Every finding is
     * logged, the allowed ones with their defect and the ones below the threshold as such.
     */
    public static void verifyNoViolations(String label, String... includeSelectors) {
        verify(label, scan(includeSelectors));
    }

    /**
     * Judges findings already collected, for example from one scan per part of a long page taken while that part was in
     * view (contrast is only measured reliably on what is on screen). Same rules as {@link #verifyNoViolations}.
     */
    public static void verify(String label, List<Finding> findings) {
        Config config = RunContextHolder.current().config();
        String failOn = failOn(config);
        Map<String, String> allowed = allowed(config);
        for (Finding finding : findings) {
            String defect = allowed.get(finding.rule());
            if (defect != null) {
                LoggerUtils.info(label + ": allowed accessibility violation (" + defect + "): " + finding.describe());
            } else if (!failsAt(finding, failOn)) {
                LoggerUtils.info(label + ": accessibility violation below '" + failOn + "': " + finding.describe());
            }
        }
        List<Finding> failing = failing(findings, failOn, allowed);
        StringBuilder message = new StringBuilder(label + " has no accessibility violations at '" + failOn + "' or above");
        if (!failing.isEmpty()) {
            message.append(" (found ").append(failing.size()).append("): ");
            failing.forEach(f -> message.append(System.lineSeparator()).append(f.describe()));
        }
        Verify.isTrue(message.toString(), failing.isEmpty());
    }

    // The findings that fail: at or above the impact, and not allowed
    static List<Finding> failing(List<Finding> findings, String failOn, Map<String, String> allowed) {
        return findings.stream().filter(f -> failsAt(f, failOn) && !allowed.containsKey(f.rule())).toList();
    }

    static boolean failsAt(Finding finding, String failOn) {
        return IMPACTS.indexOf(finding.impact()) >= IMPACTS.indexOf(failOn);
    }

    static List<String> tags(Config config) {
        return Arrays.stream(config.require(TAGS_KEY).split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    static String failOn(Config config) {
        String value = config.require(FAIL_ON_KEY).trim().toLowerCase(Locale.ROOT);
        if (!IMPACTS.contains(value)) {
            throw new ConfigException("Config key '" + FAIL_ON_KEY + "' for " + config.description() + " must be one of "
                    + IMPACTS + ", but is '" + value + "'.");
        }
        return value;
    }

    // rule id -> the defect it stands for; an entry without a defect is an error, because it would hide a problem silently
    static Map<String, String> allowed(Config config) {
        Map<String, String> allowed = new LinkedHashMap<>();
        for (String key : config.keysWithPrefix(ALLOW_PREFIX)) {
            String defect = config.get(key).orElse("").trim();
            if (defect.isEmpty()) {
                throw new ConfigException("Config key '" + key + "' for " + config.description()
                        + " must name the defect the allowed violation stands for.");
            }
            allowed.put(key.substring(ALLOW_PREFIX.length()), defect);
        }
        return allowed;
    }
}
