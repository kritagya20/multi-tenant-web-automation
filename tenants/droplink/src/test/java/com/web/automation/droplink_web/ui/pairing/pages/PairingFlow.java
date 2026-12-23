package com.web.automation.droplink_web.ui.pairing.pages;

import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.droplink_web.ui.approval.pages.ApprovalFlow;
import com.web.automation.droplink_web.ui.home.pages.HomeFlow;
import com.web.automation.droplink_web.ui.invite.pages.InviteFlow;
import com.web.automation.droplink_web.ui.join.pages.JoinFlow;
import com.web.automation.droplink_web.ui.line.pages.LineFlow;
import com.web.automation.ui.driver.BrowserSession;

/** Two people with a browser each, from the invitation to the connection. Each step names the person who does it. */
public class PairingFlow {

    private final BrowserSession creator;
    private final BrowserSession joiner;
    private final HomeFlow home = new HomeFlow();
    private final InviteFlow invitation = new InviteFlow();
    private final JoinFlow join = new JoinFlow();
    private final ApprovalFlow approval = new ApprovalFlow();
    private final LineFlow line = new LineFlow();

    public PairingFlow(BrowserSession creator, BrowserSession joiner) {
        this.creator = creator;
        this.joiner = joiner;
    }

    // The creator invites without a file and copies the link
    public InviteLink invite() {
        return creator.call(() -> {
            home.inviteWithoutFile();
            return invitation.copyLink();
        });
    }

    // The joiner opens the link and asks; both then see the same number
    public String askByLink(InviteLink link) {
        joiner.run(() -> join.joinByLink(link));
        return verifySameNumber();
    }

    // The same with a code, or a whole link, in the text field
    public String askByTyping(String codeOrLink) {
        joiner.run(() -> join.joinByTyping(codeOrLink));
        return verifySameNumber();
    }

    public void approve() {
        creator.run(approval::approve);
    }

    public void refuse() {
        creator.run(approval::refuse);
    }

    // A connection as the link gives it: both sides know that nobody is in between
    public void connectByLink(InviteLink link) {
        askByLink(link);
        approve();
        verifyConnectedAndChecked();
    }

    public InviteLink connect() {
        InviteLink link = invite();
        connectByLink(link);
        return link;
    }

    public void verifyConnectedAndChecked() {
        onBoth(() -> {
            line.verifyConnected();
            line.verifyChecked();
        });
    }

    public void verifyConnectedButNotChecked() {
        onBoth(() -> {
            line.verifyConnected();
            line.verifyNotChecked();
        });
    }

    public void onBoth(Runnable steps) {
        creator.run(steps);
        joiner.run(steps);
    }

    private String verifySameNumber() {
        String number = joiner.call(approval::verifyAsking);
        creator.run(() -> approval.verifyAskedAbout(number));
        return number;
    }
}
