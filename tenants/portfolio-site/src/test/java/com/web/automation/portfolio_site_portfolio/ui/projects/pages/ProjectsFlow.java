package com.web.automation.portfolio_site_portfolio.ui.projects.pages;

import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;

import java.util.List;

public class ProjectsFlow {

    private final ProjectsActions actions;

    public ProjectsFlow() {
        this.actions = new ProjectsActions();
    }

    public void openProjectsSection() {
        actions.scrollToProjects();
    }

    // The counter reads NN / total, the card in front matches it, and the buttons stop at both ends
    public void verifyCarouselStepsThroughEveryProject() {
        int total = actions.getCardCount();
        Verify.equals("Counter total", twoDigits(total), actions.getTotal());
        verifyPosition(1);
        Verify.isFalse("Previous disabled on the first project", actions.isPreviousEnabled());

        for (int number = 2; number <= total; number++) {
            actions.clickNext();
            verifyPosition(number);
        }
        Verify.isFalse("Next disabled on the last project", actions.isNextEnabled());
        Verify.isTrue("Previous enabled on the last project", actions.isPreviousEnabled());

        actions.clickPrevious();
        verifyPosition(total - 1);
    }

    public void verifyArrowKeysMoveCarousel() {
        verifyPosition(1);
        actions.pressArrow(Keys.ARROW_RIGHT);
        verifyPosition(2);
        actions.pressArrow(Keys.ARROW_LEFT);
        verifyPosition(1);
        actions.pressArrow(Keys.ARROW_LEFT);
        verifyPosition(1);
    }

    // Arrow keys typed into a form field move the text cursor, not the carousel
    public void verifyArrowKeysIgnoredWhileTyping() {
        String before = actions.getCounter();
        actions.pressArrowInContactField(Keys.ARROW_RIGHT);
        actions.pressArrowInContactField(Keys.ARROW_RIGHT);
        Verify.equals("Carousel unchanged by arrows typed in a field", before, actions.getCounter());
    }

    // Each project either links to its public repository or is marked internal; links open in a new tab
    public void verifyProjectLinks(String repositoryPrefix, String profileUrl) {
        List<WebElement> cards = actions.getCards();
        for (int i = 0; i < cards.size(); i++) {
            WebElement card = cards.get(i);
            String title = actions.getCardTitle(card);
            List<WebElement> code = actions.getCodeLinks(card);
            List<WebElement> live = actions.getLiveLinks(card);
            LoggerUtils.info("Project " + (i + 1) + ": " + title + " (code links " + code.size() + ", live links " + live.size() + ")");
            if (code.isEmpty() && live.isEmpty()) {
                Verify.isTrue(title + " is marked internal", actions.hasInternalBadge(card));
                continue;
            }
            Verify.isFalse(title + " is not marked internal", actions.hasInternalBadge(card));
            for (WebElement link : code) {
                Verify.isTrue(title + " code link is a repository (" + link.getAttribute("href") + ")",
                        link.getAttribute("href").startsWith(repositoryPrefix));
                verifyOpensInNewTab(title + " code link", link);
            }
            for (WebElement link : live) {
                Verify.isTrue(title + " live link is https", link.getAttribute("href").startsWith("https://"));
                verifyOpensInNewTab(title + " live link", link);
            }
        }
        WebElement cta = actions.getGithubCta();
        Verify.equals("GitHub call to action", profileUrl, cta.getAttribute("href"));
        verifyOpensInNewTab("GitHub call to action", cta);
    }

    private void verifyPosition(int number) {
        Verify.equals("Project counter", twoDigits(number), actions.awaitCounter(twoDigits(number)));
        Verify.equals("Card in front", String.valueOf(number), String.valueOf(actions.getActiveCardNumber()));
    }

    // A new tab, and the opened page gets no handle back to this one
    private static void verifyOpensInNewTab(String label, WebElement link) {
        Verify.equals(label + " opens in a new tab", "_blank", link.getAttribute("target"));
        String rel = String.valueOf(link.getAttribute("rel"));
        Verify.isTrue(label + " sets rel noopener or noreferrer (" + rel + ")", rel.contains("noopener") || rel.contains("noreferrer"));
    }

    private static String twoDigits(int number) {
        return String.format("%02d", number);
    }
}
