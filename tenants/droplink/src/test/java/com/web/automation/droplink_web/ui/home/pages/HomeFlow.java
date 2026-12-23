package com.web.automation.droplink_web.ui.home.pages;

import com.web.automation.droplink_web.helpers.PageFiles;
import com.web.automation.droplink_web.helpers.TestFiles;
import com.web.automation.ui.browser.BrowserViewport;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.utils.Verify;

import java.nio.file.Path;
import java.util.List;

/** Choosing what to hand over, up to the moment an invitation is made. */
public class HomeFlow {

    private static final String TITLE = "Hand someone a file";

    private final HomeActions actions;

    public HomeFlow() {
        this.actions = new HomeActions();
    }

    public void chooseFile(String name, int bytes) {
        try (TestFiles files = new TestFiles()) {
            actions.chooseFile(files.create(name, bytes)); // the page only reads the name and size here
        }
    }

    // For a file that is sent later: it has to stay where it is until then
    public void chooseFile(Path file) {
        actions.chooseFile(file);
    }

    public void chooseFileNamed(String name, int bytes) {
        actions.chooseFileNamed(name, bytes);
    }

    public void inviteWithoutFile() {
        actions.clickInviteInstead();
    }

    public void verifyHome() {
        Verify.equals("Screen title", TITLE, actions.awaitTitle(TITLE));
    }

    public void dropFile(String name, int bytes) {
        PageFiles.Drop drop = PageFiles.drop(List.of(name), bytes);
        Verify.isTrue("The page offers to take the file held over it", drop.hintShown());
        Verify.isTrue("The page keeps the browser from opening the dropped file", drop.staysOnPage());
    }

    public void dropFiles(List<String> names, int bytes) {
        PageFiles.drop(names, bytes);
    }

    public void verifyDroppedTextIsIgnored(String text) {
        PageFiles.Drop drop = PageFiles.dropText(text);
        Verify.isFalse("The page offers to take dragged text", drop.hintShown());
        Verify.isTrue("The page keeps the browser from opening the dropped text", drop.staysOnPage());
        verifyStillHome();
        Verify.isFalse("A problem is shown", actions.isProblemShown());
    }

    // Refused before anything left the device: the reason is on screen and no server was contacted
    public void verifyRefused(String problem) {
        Verify.equals("Problem shown", problem, actions.getProblem());
        verifyStillHome();
    }

    public void verifyNothingWiderThanPhone(int width, int height) {
        BrowserViewport.set(width, height, true);
        Verify.isFalse("The page is wider than a phone's screen", actions.isWiderThanScreen());
        BrowserViewport.reset();
    }

    private void verifyStillHome() {
        Verify.equals("Screen title", TITLE, actions.getTitle());
        Verify.isTrue("No server is contacted", WebSocketRecorder.openedAddresses().isEmpty());
    }
}
