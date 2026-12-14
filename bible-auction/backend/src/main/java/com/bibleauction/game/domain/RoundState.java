package com.bibleauction.game.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything that happens inside one round. Owned and mutated only by the engine under the room lock. */
public class RoundState {
    private final UUID id = UUID.randomUUID();
    private final int number;
    private final QuestionData question;

    private final Map<String, Bid> bids = new LinkedHashMap<>();
    private final Set<String> tiedPlayerIds = new LinkedHashSet<>();
    private final Map<String, Bid> tieBreakBids = new LinkedHashMap<>();
    private boolean tieBreakHeld;
    private int tiedAmount;

    /** Final answering order after the auction (highest bid first). */
    private final List<String> auctionOrder = new ArrayList<>();
    private final Deque<String> answerQueue = new ArrayDeque<>();
    private final Set<String> attempted = new HashSet<>();
    private final List<AnswerAttempt> attempts = new ArrayList<>();
    private String currentAnswererId;
    private boolean currentIsSteal;
    private boolean stealUsed;
    private String stealDisplacedId;

    private final Map<String, Set<PowerType>> powersUsed = new HashMap<>();
    private final List<PowerUse> powerLog = new ArrayList<>();
    private final Map<String, Integer> coinChanges = new LinkedHashMap<>();
    private String winnerId;
    private boolean resolved;
    private String resultMessage;

    public record PowerUse(String playerId, PowerType type) {
    }

    public RoundState(int number, QuestionData question) {
        this.number = number;
        this.question = question;
    }

    public UUID id() { return id; }
    public int number() { return number; }
    public QuestionData question() { return question; }
    public Map<String, Bid> bids() { return bids; }
    public Set<String> tiedPlayerIds() { return tiedPlayerIds; }
    public Map<String, Bid> tieBreakBids() { return tieBreakBids; }
    public boolean tieBreakHeld() { return tieBreakHeld; }
    public int tiedAmount() { return tiedAmount; }
    public List<String> auctionOrder() { return auctionOrder; }
    public Deque<String> answerQueue() { return answerQueue; }
    public Set<String> attempted() { return attempted; }
    public List<AnswerAttempt> attempts() { return attempts; }
    public String currentAnswererId() { return currentAnswererId; }
    public boolean currentIsSteal() { return currentIsSteal; }
    public boolean stealUsed() { return stealUsed; }
    public List<PowerUse> powerLog() { return powerLog; }
    public Map<String, Integer> coinChanges() { return coinChanges; }
    public String winnerId() { return winnerId; }
    public boolean resolved() { return resolved; }
    public String resultMessage() { return resultMessage; }

    public void startTieBreak(Set<String> tiedIds, int amount) {
        tieBreakHeld = true;
        tiedAmount = amount;
        tiedPlayerIds.addAll(tiedIds);
    }

    /** The amount at stake for a player: their sudden-death raise if they made one, else their sealed bid. */
    public int effectiveBid(String playerId) {
        Bid tie = tieBreakBids.get(playerId);
        if (tie != null && !tie.isPass()) {
            return tie.amount();
        }
        Bid bid = bids.get(playerId);
        return bid == null ? 0 : bid.amount();
    }

    public void setCurrentAnswerer(String playerId, boolean viaSteal) {
        currentAnswererId = playerId;
        currentIsSteal = viaSteal;
    }

    public void markStealUsed(String displacedId) {
        stealUsed = true;
        stealDisplacedId = displacedId;
    }

    public String stealDisplacedId() { return stealDisplacedId; }

    public boolean hasUsedPower(String playerId, PowerType type) {
        return powersUsed.getOrDefault(playerId, Set.of()).contains(type);
    }

    public void recordPower(String playerId, PowerType type) {
        powersUsed.computeIfAbsent(playerId, k -> EnumSet.noneOf(PowerType.class)).add(type);
        powerLog.add(new PowerUse(playerId, type));
    }

    public void addCoinChange(String playerId, int delta) {
        coinChanges.merge(playerId, delta, Integer::sum);
    }

    public void resolve(String winnerId, String message) {
        this.winnerId = winnerId;
        this.resultMessage = message;
        this.resolved = true;
        this.currentAnswererId = null;
        this.currentIsSteal = false;
    }
}
