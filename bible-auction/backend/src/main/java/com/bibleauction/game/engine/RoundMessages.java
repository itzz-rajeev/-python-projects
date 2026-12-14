package com.bibleauction.game.engine;

import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

import org.springframework.stereotype.Component;

import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.RoundState;

/** Light-hearted headline for the round result screen. */
@Component
public class RoundMessages {
    private final RandomGenerator random = RandomGenerator.getDefault();

    public String headline(GameRoom room, RoundState round, String winnerId) {
        List<AnswerAttempt> attempts = round.attempts();
        if (round.auctionOrder().isEmpty()) {
            return pick("EVERYONE PASSED! NOT EVEN A MUSTARD SEED OF FAITH IN THIS ROOM.",
                    "NOBODY BID! THE SILENCE WAS LOUDER THAN JERICHO'S WALLS FALLING.");
        }
        if (winnerId != null) {
            AnswerAttempt win = attempts.get(attempts.size() - 1);
            String name = name(room, win.playerId());
            if (win.viaSteal()) {
                return name + " STOLE THE SPOTLIGHT AND WALKED AWAY WITH " + win.coinDelta() + " COINS!";
            }
            if (attempts.size() > 1) {
                return name + " SWOOPED IN AFTER " + (attempts.size() - 1) + " WRONG "
                        + (attempts.size() == 2 ? "ANSWER" : "ANSWERS") + " AND CASHED IN!";
            }
            if (win.stake() >= 500) {
                return pick(name + " BET BIG WITH " + win.stake() + " COINS AND IT PAID OFF!",
                        name + " WENT FULL DAVID-VS-GOLIATH WITH " + win.stake() + " COINS... AND WON!");
            }
            return pick(name + " NAILED IT! +" + win.coinDelta() + " COINS.",
                    "WELL DONE, GOOD AND FAITHFUL " + name + "! +" + win.coinDelta() + " COINS.");
        }
        AnswerAttempt biggest = attempts.stream()
                .min(java.util.Comparator.comparingInt(AnswerAttempt::coinDelta))
                .orElse(null);
        if (biggest != null && biggest.stake() >= 300) {
            return name(room, biggest.playerId()) + " JUST RISKED " + biggest.stake()
                    + " COINS AND GOT THE ANSWER WRONG!";
        }
        return pick("NOBODY GOT IT! TIME TO DUST OFF THOSE BIBLES.",
                "ALL WRONG! EVEN THE PHARISEES WOULD BE SCRATCHING THEIR HEADS.");
    }

    private String name(GameRoom room, String playerId) {
        return room.player(playerId).map(p -> p.username().toUpperCase(Locale.ROOT)).orElse("SOMEONE");
    }

    private String pick(String... options) {
        return options[random.nextInt(options.length)];
    }
}
