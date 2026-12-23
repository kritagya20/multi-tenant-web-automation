package com.web.automation.droplink_web.api.rejoin.pages;

import com.web.automation.droplink_web.constants.CloseCodes;
import com.web.automation.droplink_web.constants.ServerErrors;
import com.web.automation.droplink_web.helpers.PairedDevices;
import com.web.automation.droplink_web.helpers.SignallingDevice;
import com.web.automation.droplink_web.helpers.SignallingServer;
import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.utils.Verify;

/** How a device that lost its connection gets its place back. */
public class RejoinApiFlow {

    private final SignallingServer server;

    public RejoinApiFlow(SignallingServer server) {
        this.server = server;
    }

    public void verifyRejoinReplacesTheOldConnection() {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect();
             SignallingDevice returned = server.connect()) {
            PairedDevices paired = PairedDevices.pair(creator, joiner);
            String newToken = returned.rejoin(paired.code(), paired.creatorToken()).text("token");
            Verify.isFalse("The new token is the old one", newToken.equals(paired.creatorToken()));
            creator.expectError(ServerErrors.REPLACED);
            creator.expectClose(CloseCodes.NORMAL);
        }
    }

    // The answer to the first rejoin never reaches the device, so it still has only the old token
    public void verifyOldTokenWorksUntilTheNewOneArrived() {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect();
             SignallingDevice first = server.connect(); SignallingDevice second = server.connect()) {
            PairedDevices paired = PairedDevices.pair(creator, joiner);
            first.rejoin(paired.code(), paired.creatorToken());
            first.close();
            second.rejoin(paired.code(), paired.creatorToken());
            second.ping();
        }
    }

    public void verifySpentAndUnknownTokensFail(String unknownToken) {
        try (SignallingDevice creator = server.connect(); SignallingDevice joiner = server.connect();
             SignallingDevice returned = server.connect()) {
            PairedDevices paired = PairedDevices.pair(creator, joiner);
            returned.rejoin(paired.code(), paired.creatorToken());
            returned.ping(); // proves the new token arrived, which ends the old one

            verifyRejoinIsRefused(paired.code(), paired.creatorToken());
            verifyRejoinIsRefused(paired.code(), unknownToken);
        }
    }

    private void verifyRejoinIsRefused(String code, String token) {
        try (SignallingDevice device = server.connect()) {
            device.send(ClientMessage.rejoin(code, token));
            device.expectError(ServerErrors.ROOM_NOT_FOUND);
            device.expectClose(CloseCodes.POLICY_VIOLATION);
        }
    }
}
