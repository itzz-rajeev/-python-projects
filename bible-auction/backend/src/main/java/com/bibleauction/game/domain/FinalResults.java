package com.bibleauction.game.domain;

import java.util.List;

public record FinalResults(List<Standing> standings, List<Award> awards) {

    public record Standing(int rank, String playerId, String username, String avatar, int coins,
                           int correct, int attempts, int coinsLost) {
    }

    public record Award(String key, String title, String description, String playerId, String username,
                        String avatar, String value) {
    }
}
