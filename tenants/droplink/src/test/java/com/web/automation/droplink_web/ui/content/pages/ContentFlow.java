package com.web.automation.droplink_web.ui.content.pages;

import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.models.PageLink;
import com.web.automation.droplink_web.ui.dialog.pages.DialogFlow;
import com.web.automation.ui.browser.BrowserViewport;
import com.web.automation.utils.Verify;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reading about Droplink on its own page. */
public class ContentFlow {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d ()-]{8,}\\d");

    private final ContentActions actions;

    public ContentFlow() {
        this.actions = new ContentActions();
    }

    // On a very large screen the first section is on screen without scrolling
    public void useScreen(int width, int height) {
        BrowserViewport.set(width, height, false);
    }

    // The address stays free of a #, because the page would read it as an invitation
    public void verifyMenuScrollsTo(String section) {
        actions.scrollToTop();
        Verify.isFalse("Section " + section + " is on screen before the click", actions.isHeadingInView(section));
        actions.clickMenu(section);
        Verify.isTrue("Section " + section + " scrolls into view", actions.awaitHeadingInView(section));
        Verify.equals("Address", InviteLink.siteUrl(), actions.getAddress());
    }

    public void verifyHomeSectionsShown(int sections) {
        Verify.numericEquals("Sections of the home page", String.valueOf(sections), String.valueOf(actions.countHomeSections()));
    }

    // During a session the answers open over the page, so nobody has to leave it to read them
    public void verifyQuestionsOpenInDialog(String title) {
        DialogFlow dialog = new DialogFlow("answers");
        actions.clickFooterQuestions();
        dialog.verifyOpen(title);
        dialog.close();
    }

    public void verifyFirstQuestionIsOpen(int questions) {
        Verify.numericEquals("Number of questions", String.valueOf(questions), String.valueOf(actions.countQuestions()));
        for (int index = 0; index < questions; index++) {
            Verify.equals("Answer " + (index + 1) + " is shown", String.valueOf(index == 0), String.valueOf(actions.isAnswerShown(index)));
        }
    }

    public void openQuestions(List<Integer> indexes) {
        indexes.forEach(actions::clickQuestion);
    }

    public void verifyAnswersShown(List<Integer> indexes) {
        for (int index : indexes) {
            Verify.isTrue("Answer " + (index + 1) + " is shown", actions.isAnswerShown(index));
        }
    }

    // Exactly these links, each in a new tab that learns nothing about this page
    public void verifyLinks(Map<String, Object> addressByTestId, String target, String rel) {
        List<PageLink> links = actions.getLinks();
        Verify.numericEquals("Number of links", String.valueOf(addressByTestId.size()), String.valueOf(links.size()));
        for (PageLink link : links) {
            Verify.equals("Address of " + link.testId(), String.valueOf(addressByTestId.get(link.testId())), link.href());
            Verify.equals("Tab of " + link.testId(), target, link.target());
            Verify.equals("Protection of " + link.testId(), rel, link.rel());
        }
    }

    public void verifyNoPrivateContactDetails() {
        String text = actions.getAllText();
        Verify.present("Text of the page", text.substring(0, 20));
        verifyAbsent("an email address", EMAIL, text);
        verifyAbsent("a phone number", PHONE, text);
        for (PageLink link : actions.getLinks()) {
            Verify.isFalse("Link " + link.testId() + " writes or calls somebody", link.href().matches("(?i)(mailto|tel|sms):.*"));
        }
    }

    private static void verifyAbsent(String what, Pattern pattern, String text) {
        Matcher match = pattern.matcher(text);
        Verify.equals("Text that looks like " + what, "none", match.find() ? match.group() : "none");
    }
}
