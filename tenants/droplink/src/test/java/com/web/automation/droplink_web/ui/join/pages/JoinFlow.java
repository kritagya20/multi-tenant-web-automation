package com.web.automation.droplink_web.ui.join.pages;

import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.utils.Verify;
import org.json.JSONObject;

import java.util.List;

/** What a person sees who got an invitation, before anything is sent to a server. */
public class JoinFlow {

    private static final String HOME_TITLE = "Hand someone a file";
    private static final String INVITED_TITLE = "Someone wants to connect with you";

    private final JoinActions actions;

    public JoinFlow() {
        this.actions = new JoinActions();
    }

    public void openLink(InviteLink link) {
        actions.openInNewVisit(link.url());
    }

    public void reload() {
        actions.reloadPage();
    }

    public void openLinkInSameTab(InviteLink link) {
        actions.openInSameTab(link.url());
    }

    // Opens the link and asks to be let in
    public void joinByLink(InviteLink link) {
        openLink(link);
        actions.clickJoinInvite();
    }

    // Types a code, or pastes a whole link, on the first screen and asks to be let in
    public void joinByTyping(String codeOrLink) {
        actions.openInNewVisit(InviteLink.siteUrl());
        actions.enterPrivately(codeOrLink);
        actions.clickJoin();
    }

    // What the page asked the server for, whatever way the code was typed
    public void verifyCodeSentToServer(String code) {
        List<String> asked = WebSocketRecorder.messages().stream()
                .filter(WebSocketRecorder.Message::sent)
                .map(message -> new JSONObject(message.text()))
                .filter(message -> "join".equals(message.optString("type")))
                .map(message -> message.optString("code"))
                .toList();
        Verify.equals("Codes asked for", List.of(code).toString(), asked.toString());
    }

    // Chat apps open links to build previews, so an opened link must not contact a server
    public void verifyInvitedBy(InviteLink link) {
        Verify.equals("Screen title", INVITED_TITLE, actions.getTitle());
        Verify.isTrue("The page shows the code of the invitation", link.shownCode().equals(actions.getInviteCode()));
        Verify.isTrue("The invitation can be accepted", actions.isJoinInviteShown());
        verifyAddressIsClean();
        verifyNoServerContacted();
    }

    public void verifyNotNowForgetsInvitation() {
        actions.clickNotNow();
        Verify.equals("Screen title", HOME_TITLE, actions.getTitle());
        Verify.isFalse("The forgotten invitation can still be accepted", actions.isJoinInviteShown());
        Verify.isFalse("The forgotten invitation is called damaged", actions.isDamagedLinkWarningShown());
        verifyNoServerContacted();
    }

    public void verifyDamagedLinkWarns(String afterHash, String warning) {
        actions.openInNewVisit(InviteLink.url(afterHash));
        Verify.equals("Warning", warning, actions.getDamagedLinkWarning());
        Verify.equals("Screen title", HOME_TITLE, actions.getTitle());
        Verify.isFalse("The damaged invitation can be accepted", actions.isJoinInviteShown());
        verifyAddressIsClean();
        verifyNoServerContacted();
    }

    public void verifyCodeIsRefused(String text, String error) {
        actions.enterCode(text);
        actions.clickJoin();
        Verify.equals("Error at the code", error, actions.getCodeError());
        Verify.isTrue("The code field is marked invalid", actions.isCodeMarkedInvalid());
        Verify.isTrue("The code field has the focus", actions.isCodeFocused());
        verifyNoServerContacted();
    }

    // The secret must not stay in the address bar or the history
    private void verifyAddressIsClean() {
        Verify.isTrue("Nothing after the # is left in the address", InviteLink.siteUrl().equals(actions.getAddress()));
    }

    private static void verifyNoServerContacted() {
        Verify.isTrue("No server is contacted", WebSocketRecorder.openedAddresses().isEmpty());
    }
}
