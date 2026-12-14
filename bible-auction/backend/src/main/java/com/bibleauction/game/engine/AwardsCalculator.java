package com.bibleauction.game.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import org.springframework.stereotype.Component;

import com.bibleauction.game.domain.FinalResults;
import com.bibleauction.game.domain.FinalResults.Award;
import com.bibleauction.game.domain.FinalResults.Standing;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;

/** Builds the final leaderboard and the fun end-of-game awards. Ties go to whoever joined first. */
@Component
public class AwardsCalculator {

    public FinalResults calculate(GameRoom room) {
        List<Player> ranked = room.ranking();
        List<Standing> standings = new ArrayList<>();
        int rank = 0;
        Integer previousCoins = null;
        for (int i = 0; i < ranked.size(); i++) {
            Player p = ranked.get(i);
            if (previousCoins == null || p.coins() != previousCoins) {
                rank = i + 1;
                previousCoins = p.coins();
            }
            standings.add(new Standing(rank, p.id(), p.username(), p.avatar(), p.coins(),
                    p.stats().correct(), p.stats().attempts(), p.stats().coinsLost()));
        }

        List<Award> awards = new ArrayList<>();
        if (!ranked.isEmpty()) {
            Player champ = ranked.get(0);
            awards.add(award("CHAMPION", "Overall Champion", "Richest player at the final bell", champ,
                    String.format("%,d coins", champ.coins())));
        }
        best(ranked, p -> p.stats().totalBid() > 0, p -> p.stats().totalBid()).ifPresent(p ->
                awards.add(award("RISK_TAKER", "Biggest Risk Taker", "Most coins put on the line", p,
                        String.format("%,d coins bid", p.stats().totalBid()))));
        best(ranked, p -> p.stats().attempts() > 0 && p.stats().correct() > 0, p -> p.stats().accuracy()).ifPresent(p ->
                awards.add(award("ACCURATE", "Most Accurate Player", "Highest share of correct answers", p,
                        p.stats().correct() + " / " + p.stats().attempts() + " correct")));
        best(ranked, p -> p.stats().correct() > 0, p -> p.stats().correct()).ifPresent(p ->
                awards.add(award("SUCCESSFUL", "Most Successful Bids", "Most auctions won and answered", p,
                        p.stats().correct() + " correct answers")));
        best(ranked, p -> p.stats().coinsLost() > 0, p -> p.stats().coinsLost()).ifPresent(p ->
                awards.add(award("COINS_LOST", "Most Coins Lost", "Generous to the offering plate", p,
                        String.format("%,d coins lost", p.stats().coinsLost()))));
        best(ranked, p -> p.stats().passes() > 0 || p.stats().bidsPlaced() > 0,
                p -> p.stats().passes() * 10_000.0 - p.stats().averageBid()).ifPresent(p ->
                awards.add(award("CONSERVATIVE", "Most Conservative Player", "Slow and steady, like a tortoise", p,
                        p.stats().passes() + " passes")));
        return new FinalResults(standings, awards);
    }

    private Optional<Player> best(List<Player> players, Predicate<Player> eligible, ToDoubleFunction<Player> score) {
        // Strictly-greater comparison over join order means the earliest joiner wins a tie.
        Player winner = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Player p : players.stream().filter(eligible).sorted(Comparator.comparing(Player::joinedAt)).toList()) {
            double s = score.applyAsDouble(p);
            if (s > bestScore) {
                bestScore = s;
                winner = p;
            }
        }
        return Optional.ofNullable(winner);
    }

    private Award award(String key, String title, String description, Player p, String value) {
        return new Award(key, title, description, p.id(), p.username(), p.avatar(), value);
    }
}
