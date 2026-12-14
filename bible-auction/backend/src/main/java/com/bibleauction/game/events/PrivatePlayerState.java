package com.bibleauction.game.events;

import java.util.List;
import java.util.Map;

/** Sent only to the owning player's session. */
public record PrivatePlayerState(
        String playerId,
        String roomCode,
        long version,
        int coins,
        boolean host,
        Integer myBid,
        boolean myBidSubmitted,
        Integer myTieBreakBid,
        boolean myTieBreakSubmitted,
        Map<String, Integer> powers,
        List<String> activePowers,
        String hint) {
}
