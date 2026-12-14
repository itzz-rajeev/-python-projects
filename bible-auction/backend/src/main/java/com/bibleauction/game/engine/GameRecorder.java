package com.bibleauction.game.engine;

import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.PowerType;

/**
 * Durable audit trail of a game. Implementations must copy whatever they need from the room
 * synchronously (the caller holds the room lock) and may write asynchronously.
 */
public interface GameRecorder {
    void roomCreated(GameRoom room);

    void playerJoined(GameRoom room, Player player);

    void playerLeft(GameRoom room, Player player);

    void sessionStarted(GameRoom room);

    void roundStarted(GameRoom room);

    void bidsClosed(GameRoom room);

    void answerRecorded(GameRoom room, AnswerAttempt attempt);

    void powerUsed(GameRoom room, Player player, PowerType type);

    void roundCompleted(GameRoom room);

    void gameFinished(GameRoom room);

    void roomClosed(GameRoom room);

    void chatMessage(GameRoom room, Player player, String message);

    GameRecorder NO_OP = new GameRecorder() {
        public void roomCreated(GameRoom room) { }
        public void playerJoined(GameRoom room, Player player) { }
        public void playerLeft(GameRoom room, Player player) { }
        public void sessionStarted(GameRoom room) { }
        public void roundStarted(GameRoom room) { }
        public void bidsClosed(GameRoom room) { }
        public void answerRecorded(GameRoom room, AnswerAttempt attempt) { }
        public void powerUsed(GameRoom room, Player player, PowerType type) { }
        public void roundCompleted(GameRoom room) { }
        public void gameFinished(GameRoom room) { }
        public void roomClosed(GameRoom room) { }
        public void chatMessage(GameRoom room, Player player, String message) { }
    };
}
