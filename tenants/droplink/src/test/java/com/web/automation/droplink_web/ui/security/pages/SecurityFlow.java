package com.web.automation.droplink_web.ui.security.pages;

import com.web.automation.core.config.Config;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.droplink_web.api.DroplinkServices;
import com.web.automation.droplink_web.helpers.InviteLink;
import com.web.automation.ui.browser.WebSocketRecorder;
import com.web.automation.utils.Verify;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the page gives away and whom it talks to. */
public class SecurityFlow {

    private static final Pattern ORIGIN = Pattern.compile("(?:https?|wss?)://[A-Za-z0-9.-]+(?::\\d+)?");
    private static final int OK = 200;
    private static final int NOT_FOUND = 404;

    private final SecurityActions actions;

    public SecurityFlow() {
        this.actions = new SecurityActions();
    }

    // Reading the home page involves nobody else, not even our own server
    public void verifyOnlyTheSiteIsContacted() {
        List<String> addresses = actions.getContactedAddresses();
        Verify.isFalse("Nothing was recorded", addresses.isEmpty());
        Verify.equals("Contacted sites", Set.of(origin(InviteLink.siteUrl())).toString(), origins(addresses).toString());
    }

    // A session needs our server to find the other device; nobody else learns about it
    public void verifyOnlyTheSiteAndItsServerAreContacted() {
        String server = DroplinkServices.SIGNALLING.resolve(RunContextHolder.current().config()).baseUrl().replaceFirst("^http", "ws");
        Set<String> expected = new TreeSet<>(Set.of(origin(InviteLink.siteUrl()), origin(server)));
        Verify.equals("Contacted sites", expected.toString(), origins(actions.getContactedAddresses()).toString());
    }

    /**
     * Neither the secret nor the file passed our server. The file's content is random, so it cannot be made smaller:
     * all messages together being smaller than the file proves that it took another way, however it might be encoded.
     */
    public void verifyServerLearnedNothing(InviteLink link, String fileName, int fileBytes) {
        List<WebSocketRecorder.Message> messages = actions.getServerMessages();
        Verify.isTrue("Messages in both directions were recorded",
                messages.stream().anyMatch(WebSocketRecorder.Message::sent) && messages.stream().anyMatch(message -> !message.sent()));
        Verify.isTrue("Every message is text that can be searched", messages.stream().noneMatch(WebSocketRecorder.Message::binary));
        Verify.isTrue("The secret is in no message", messages.stream().noneMatch(message -> message.text().contains(link.secret())));
        Verify.isTrue("The file name is in no message", messages.stream().noneMatch(message -> message.text().contains(fileName)));
        Verify.isTrue("All messages are smaller than the file", messages.stream().mapToLong(message -> message.text().length()).sum() < fileBytes);
        Verify.isTrue("The secret is in no contacted address", actions.getContactedAddresses().stream().noneMatch(address -> address.contains(link.secret())));
    }

    // Whoever uses this browser next finds nothing of the session
    public void verifyNothingIsKept(List<String> allowedNames) {
        List<String> kept = actions.getKeptNames().stream().filter(name -> !allowedNames.contains(name)).toList();
        Verify.equals("Kept in the browser", "[]", kept.toString());
        Verify.isTrue("The address names no invitation", InviteLink.siteUrl().equals(actions.getAddress()));
    }

    // Droplink's own tests, in which a real attacker sits between two connections
    public void verifyAttackPageIsGreen() {
        Config config = RunContextHolder.current().config();
        actions.openFile(config.require("droplink.attackPage"));
        for (String results : actions.awaitAttackResults(config.requireInt("droplink.attackPageTimeoutSeconds"))) {
            List<String> lines = results.lines().toList();
            Verify.equals("Failed lines", "[]", lines.stream().filter(line -> line.contains("FAIL")).toList().toString());
            Verify.equals("Last line", "ALL PASSED", lines.get(lines.size() - 1));
            Verify.isTrue("Something was tested", lines.size() > 1);
        }
    }

    public String openPublicCode() {
        String address = actions.getScriptAddress();
        actions.openFile(address);
        Verify.numericEquals("Status of the page's code", String.valueOf(OK), String.valueOf(actions.getStatus()));
        return address;
    }

    // Any other address in the code would be something the owner did not mean to publish
    public void verifyCodeNamesOnly(List<String> expectedOrigins) {
        Set<String> found = new TreeSet<>();
        Matcher match = ORIGIN.matcher(actions.getFileText());
        while (match.find()) {
            found.add(match.group());
        }
        Verify.equals("Addresses in the page's code", new TreeSet<>(expectedOrigins).toString(), found.toString());
    }

    public void verifySourceMapIsNotPublished(String codeAddress) {
        actions.openFile(codeAddress + ".map");
        Verify.numericEquals("Status of the source map", String.valueOf(NOT_FOUND), String.valueOf(actions.getStatus()));
    }

    private static Set<String> origins(List<String> addresses) {
        Set<String> origins = new TreeSet<>();
        addresses.forEach(address -> origins.add(origin(address)));
        return origins;
    }

    private static String origin(String address) {
        URI uri = URI.create(address);
        return uri.getScheme() + "://" + uri.getAuthority();
    }
}
