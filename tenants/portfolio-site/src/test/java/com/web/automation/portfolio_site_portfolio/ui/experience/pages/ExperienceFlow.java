package com.web.automation.portfolio_site_portfolio.ui.experience.pages;

import com.web.automation.utils.Verify;
import com.web.automation.utils.logger.LoggerUtils;

public class ExperienceFlow {

    private final ExperienceActions actions;

    public ExperienceFlow() {
        this.actions = new ExperienceActions();
    }

    public void openExperienceSection() {
        actions.scrollToExperience();
    }

    public void verifyCardCount(int expected) {
        Verify.equals("Number of roles on the timeline", String.valueOf(expected), String.valueOf(actions.getCardCount()));
    }

    // Desktop: every card lists its role, its highlights and its skills inline; the dossier button is a phone control
    public void verifyEveryRoleShowsHighlights() {
        int cards = actions.getCardCount();
        for (int i = 0; i < cards; i++) {
            String heading = actions.getCardHeading(i);
            LoggerUtils.info("Card " + (i + 1) + ": " + heading);
            Verify.isFalse("Card " + (i + 1) + " names its role and company", heading.startsWith(" ·") || heading.endsWith("· "));
            Verify.isTrue("Card " + (i + 1) + " shows highlights", actions.getVisibleHighlightCount(i) > 0);
            Verify.isTrue("Card " + (i + 1) + " shows skills", actions.getVisibleSkillTagCount(i) > 0);
            Verify.isFalse("Card " + (i + 1) + " has no dossier button on desktop", actions.isDetailsButtonShown(i));
        }
    }

    // Phones: each card's details open a dossier about that same role, and the close button dismisses it
    public void verifyEveryCardOpensItsDossier() {
        int cards = actions.getCardCount();
        for (int i = 0; i < cards; i++) {
            String cardHeading = actions.getCardHeading(i);
            LoggerUtils.info("Card " + (i + 1) + ": " + cardHeading);
            actions.clickDetails(i);
            Verify.isTrue("Dossier open", actions.awaitModalOpen());
            Verify.equals("Dossier heading of card " + (i + 1), cardHeading, actions.getModalHeading());
            Verify.isTrue("Page behind the dossier does not scroll", actions.isPageScrollLocked());
            actions.clickModalClose();
            Verify.isTrue("Dossier closed by its close button", actions.awaitModalClosed());
        }
    }

    public void verifyEscapeClosesDossier() {
        actions.clickDetails(0);
        Verify.isTrue("Dossier open", actions.awaitModalOpen());
        actions.pressEscape();
        Verify.isTrue("Dossier closed by Escape", actions.awaitModalClosed());
        Verify.isFalse("Page scrolls again", actions.isPageScrollLocked());
    }

    public void verifyBackdropClosesDossier() {
        actions.clickDetails(0);
        Verify.isTrue("Dossier open", actions.awaitModalOpen());
        actions.clickOverlayOutsideModal();
        Verify.isTrue("Dossier closed by a click beside it", actions.awaitModalClosed());
    }
}
