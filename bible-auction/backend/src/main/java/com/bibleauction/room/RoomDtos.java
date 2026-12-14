package com.bibleauction.room;

import com.bibleauction.game.domain.GameMode;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class RoomDtos {
    private RoomDtos() {
    }

    public record CreateRoomRequest(
            @NotBlank @Size(min = 2, max = 16) String username,
            @NotBlank String avatar,
            GameMode mode,
            Integer totalRounds,
            Integer startingCoins,
            Integer minPlayers,
            Integer maxPlayers,
            Boolean chatEnabled,
            Integer bidSeconds,
            Integer answerSeconds) {
    }

    public record JoinRoomRequest(
            @NotBlank @Size(min = 2, max = 16) String username,
            @NotBlank String avatar) {
    }

    public record JoinResponse(String roomCode, String playerId, String username, String token) {
    }

    public record RoomPreview(String roomCode, String mode, int playerCount, int maxPlayers, String phase,
                              boolean joinable, String hostName) {
    }

    public record MetaResponse(java.util.List<String> avatars, java.util.List<ModeInfo> modes) {
    }

    public record ModeInfo(String id, String name, boolean playable, int minPlayers, int maxPlayers) {
    }
}
