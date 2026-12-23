package com.web.automation.portfolio_site_portfolio.ui.footer.pages;

import com.web.automation.data.provider.TestData;
import com.web.automation.ui.browser.BrowserFetch;
import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class FooterFlow {

    private final FooterActions actions;

    public FooterFlow() {
        this.actions = new FooterActions();
    }

    public void openFooter() {
        actions.scrollToFooter();
    }

    // The stats file has the fields the footer reads, with sane values
    public Map<String, Object> verifyStatsFile() {
        BrowserFetch.Response response = actions.fetchStatsFile();
        Verify.equals("Stats file HTTP status", "200", String.valueOf(response.status()));
        Map<String, Object> stats = response.json();
        Verify.isTrue("totalViews is a number", stats.get("totalViews") instanceof Number);
        Verify.isTrue("totalUniques is a number", stats.get("totalUniques") instanceof Number);
        Verify.isTrue("daily breakdown present", stats.get("daily") instanceof Map);
        long views = ((Number) stats.get("totalViews")).longValue();
        long uniques = ((Number) stats.get("totalUniques")).longValue();
        Verify.isTrue("Views (" + views + ") not below unique visitors (" + uniques + ")", views >= uniques && uniques >= 0);
        Instant.parse(String.valueOf(stats.get("lastUpdated")));
        LoggerUtils.info("Stats file: " + views + " views, " + uniques + " unique, updated " + stats.get("lastUpdated"));
        return stats;
    }

    // The footer shows the file's count as an ordinal ("468th"). The live site also reads the newest copy straight
    // from the repository, which can only be newer, so the shown count is never below the file's.
    public void verifyVisitorCountShown(long countInFile) {
        String text = actions.awaitVisitorCountText();
        Verify.isTrue("Count shown as an ordinal (" + text + ")", text.matches("\\d+(st|nd|rd|th)"));
        long shown = Long.parseLong(text.replaceAll("\\D", ""));
        Verify.isTrue("Count shown (" + shown + ") not below the stats file (" + countInFile + ")", shown >= countInFile);
    }

    // The daily job keeps the file current; an old file means the job stopped
    public void verifyStatsFileFresh(Map<String, Object> stats, int maxAgeDays) {
        Instant updated = Instant.parse(String.valueOf(stats.get("lastUpdated")));
        long ageHours = Duration.between(updated, Instant.now()).toHours();
        Verify.isTrue("Stats updated within " + maxAgeDays + " days (" + ageHours + " h ago)", ageHours <= maxAgeDays * 24L);
    }

    // With the stats file unreachable the footer still shows a count (built into the page), never the placeholder
    public void verifyFallbackCountWhenStatsBlocked() {
        actions.blockStatsFileAndReload();
        Verify.equals("Stats file unreachable", "-1", String.valueOf(actions.fetchStatsFile().status()));
        actions.scrollToFooter();
        String text = actions.awaitVisitorCountText();
        Verify.isTrue("Fallback count shown as an ordinal (" + text + ")", text.matches("\\d+(st|nd|rd|th)"));
    }

    // The socials dock: expected labels in order, the expected address for each, and safe new-tab links
    public void verifySocialLinks(TestData expected) {
        List<WebElement> links = actions.getDockLinks();
        List<String> labels = expected.getArray("labels");
        Verify.equals("Number of social links", String.valueOf(labels.size()), String.valueOf(links.size()));
        for (int i = 0; i < labels.size(); i++) {
            WebElement link = links.get(i);
            String label = labels.get(i);
            Verify.equals("Social link " + (i + 1), label, link.getAttribute("aria-label"));
            String href = link.getAttribute("href");
            if (href.startsWith("mailto:")) {
                Verify.equals(label + " matches the contact email", actions.getContactEmailHref(), href);
                continue;
            }
            Verify.equals(label + " address", expected.getObject("urls").getString(label), href);
            Verify.equals(label + " opens in a new tab", "_blank", link.getAttribute("target"));
            Verify.isTrue(label + " sets rel noopener", String.valueOf(link.getAttribute("rel")).contains("noopener"));
        }
    }
}
