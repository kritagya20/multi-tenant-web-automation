package com.web.automation.droplink_web.api.serverLog.pages;

import com.web.automation.droplink_web.constants.CloseCodes;
import com.web.automation.droplink_web.helpers.ClientAddress;
import com.web.automation.droplink_web.helpers.PairedDevices;
import com.web.automation.droplink_web.helpers.ServerLog;
import com.web.automation.droplink_web.helpers.SignallingDevice;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.utils.Verify;
import com.web.automation.utils.wait.Poll;

/** Runs one whole session and reads what the server wrote about it. */
public class ServerLogApiFlow {

    private static final String LAST_LINE = "\"reason\":\"left\"";
    private static final int ATTEMPTS = 5;

    private final SignallingServer server;
    private final ServerLog log;

    public ServerLogApiFlow(SignallingServer server, ServerLog log) {
        this.server = server;
        this.log = log;
    }

    public void verifySessionLeavesNoSecretsInTheLog(String signalData) {
        String address = ClientAddress.random();
        int before = log.length();
        PairedDevices paired = runSession(address, signalData);
        String written = Poll.until("The end of the session in the server log", () -> log.since(before).contains(LAST_LINE),
                Boolean.TRUE::equals, ATTEMPTS, 1) ? log.since(before) : "";

        // Proof that this is the log of the server under test and the session is in it
        Verify.isTrue("The server log records the pairing", written.contains("\"paired\""));
        verifyAbsent("invite code", paired.code(), written);
        verifyAbsent("creator's token", paired.creatorToken(), written);
        verifyAbsent("joiner's token", paired.joinerToken(), written);
        verifyAbsent("check number", "\"" + paired.check() + "\"", written); // three digits, so only as a whole value
        verifyAbsent("client address", address, written);
        verifyAbsent("connection details", signalData, written);
    }

    private PairedDevices runSession(String address, String signalData) {
        try (SignallingDevice creator = server.connectFrom(address); SignallingDevice joiner = server.connectFrom(address)) {
            PairedDevices paired = PairedDevices.pair(creator, joiner);
            creator.send(ClientMessage.signal("offer", signalData));
            Verify.equals("Connection details the joiner receives", signalData, joiner.expect("signal").text("data"));
            creator.leave();
            joiner.expect("peer_left");
            joiner.expectClose(CloseCodes.NORMAL);
            return paired;
        }
    }

    private static void verifyAbsent(String what, String value, String text) {
        Verify.isFalse("The server log holds the " + what, text.contains(value));
    }
}
