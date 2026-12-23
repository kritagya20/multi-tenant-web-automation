package com.web.automation.droplink_web.helpers;

import com.web.automation.droplink_web.models.ClientMessage;
import com.web.automation.droplink_web.models.ServerMessage;

/**
 * What two devices know once the server has paired them.
 *
 * @param code         the invite code, used up by the pairing
 * @param check        the number both people saw and compared before the joiner was let in
 * @param creatorToken lets the creator come back after a lost connection
 * @param joinerToken  the same for the joiner
 */
public record PairedDevices(String code, String check, String creatorToken, String joinerToken) {

    // The creator opens a room, the joiner asks, the creator says yes
    public static PairedDevices pair(SignallingDevice creator, SignallingDevice joiner) {
        ServerMessage room = creator.createRoom();
        String code = room.text("code");
        String check = joiner.askToJoin(code).text("check");
        creator.send(ClientMessage.approve(creator.expect("join_request").text("request_id")));
        creator.expect("joined");
        String joinerToken = joiner.expect("joined").text("token");
        return new PairedDevices(code, check, room.text("token"), joinerToken);
    }
}
