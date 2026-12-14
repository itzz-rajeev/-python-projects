package com.bibleauction.game.events;

import java.util.List;
import java.util.Map;

import com.bibleauction.game.domain.FinalResults;

/** Everything every player in the room may see. Built only by {@link GameStateMapper}. */
public record PublicGameState(
        String roomCode,
        long version,
        String phase,
        Long phaseEndsAt,
        long serverTime,
        String hostId,
        Settings settings,
        List<PublicPlayer> players,
        int roundNumber,
        PublicRound round,
        FinalResults finalResults) {

    public record Settings(String mode, String modeName, int totalRounds, int startingCoins, int minPlayers,
                           int maxPlayers, boolean chatEnabled, int bidSeconds, int answerSeconds,
                           int minBid, int stealFee) {
    }

    public record PublicPlayer(String id, String username, String avatar, int coins, boolean ready,
                               boolean connected, boolean host, boolean left, Map<String, Integer> powers) {
    }

    public record PublicQuestion(String id, String category, String difficulty, String text, boolean hasHint) {
    }

    /** amount == 0 is a pass. */
    public record PublicBid(String playerId, int amount, Integer tieBreakAmount, int rank) {
    }

    public record PublicAttempt(String playerId, String answer, boolean correct, boolean timedOut, boolean steal,
                                int stake, int coinDelta) {
    }

    public record PublicPower(String playerId, String power) {
    }

    public record Resolution(String correctAnswer, String explanation, String reference, String winnerId,
                             Map<String, Integer> coinChanges, String message) {
    }

    public record PublicRound(
            int number,
            PublicQuestion question,
            List<String> submittedPlayerIds,
            List<String> tiedPlayerIds,
            Integer tiedAmount,
            List<String> tieBreakSubmittedIds,
            List<PublicBid> bids,
            List<String> answerOrder,
            String currentAnswererId,
            Integer currentStake,
            boolean currentIsSteal,
            boolean stealUsed,
            List<PublicAttempt> attempts,
            List<PublicPower> powersUsed,
            Resolution resolution) {
    }
}
