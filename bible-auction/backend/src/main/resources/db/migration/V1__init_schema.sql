-- Bible Auction initial schema.
-- Live game state is held in memory by the game engine (authoritative, low latency);
-- these tables are the durable record of rooms, players, rounds, bids, answers, powers,
-- chat and final leaderboards.

CREATE TABLE app_user (
    id            UUID PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL,
    email         VARCHAR(255),
    password_hash VARCHAR(100) NOT NULL,
    avatar        VARCHAR(32)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL
);
CREATE UNIQUE INDEX ux_app_user_username ON app_user (LOWER(username));
CREATE UNIQUE INDEX ux_app_user_email ON app_user (LOWER(email)) WHERE email IS NOT NULL;

CREATE TABLE question (
    id                VARCHAR(16)   PRIMARY KEY,
    category          VARCHAR(40)   NOT NULL,
    difficulty        VARCHAR(10)   NOT NULL,
    text              VARCHAR(500)  NOT NULL,
    answer            VARCHAR(200)  NOT NULL,
    accepted_answers  TEXT          NOT NULL,
    explanation       VARCHAR(1000) NOT NULL,
    scripture_ref     VARCHAR(120)  NOT NULL,
    hint              VARCHAR(300),
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    updated_at        TIMESTAMPTZ   NOT NULL
);
CREATE INDEX ix_question_category ON question (category);
CREATE INDEX ix_question_difficulty ON question (difficulty);

CREATE TABLE game_room (
    id             UUID PRIMARY KEY,
    room_code      VARCHAR(6)  NOT NULL,
    host_player_id UUID,
    status         VARCHAR(20) NOT NULL,
    game_mode      VARCHAR(20) NOT NULL,
    total_rounds   INT         NOT NULL,
    starting_coins INT         NOT NULL,
    min_players    INT         NOT NULL,
    max_players    INT         NOT NULL,
    chat_enabled   BOOLEAN     NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL,
    closed_at      TIMESTAMPTZ
);
CREATE INDEX ix_game_room_code ON game_room (room_code);
CREATE UNIQUE INDEX ux_game_room_open_code ON game_room (room_code) WHERE closed_at IS NULL;

CREATE TABLE room_player (
    id           UUID PRIMARY KEY,
    room_id      UUID        NOT NULL REFERENCES game_room (id) ON DELETE CASCADE,
    user_id      UUID        REFERENCES app_user (id) ON DELETE SET NULL,
    username     VARCHAR(32) NOT NULL,
    avatar       VARCHAR(32) NOT NULL,
    coins        INT         NOT NULL,
    is_ready     BOOLEAN     NOT NULL DEFAULT FALSE,
    is_connected BOOLEAN     NOT NULL DEFAULT FALSE,
    joined_at    TIMESTAMPTZ NOT NULL,
    left_at      TIMESTAMPTZ
);
CREATE INDEX ix_room_player_room ON room_player (room_id);

CREATE TABLE game_session (
    id            UUID PRIMARY KEY,
    room_id       UUID        NOT NULL REFERENCES game_room (id) ON DELETE CASCADE,
    game_mode     VARCHAR(20) NOT NULL,
    total_rounds  INT         NOT NULL,
    current_round INT         NOT NULL DEFAULT 0,
    game_state    VARCHAR(20) NOT NULL,
    started_at    TIMESTAMPTZ NOT NULL,
    finished_at   TIMESTAMPTZ
);
CREATE INDEX ix_game_session_room ON game_session (room_id);

CREATE TABLE game_round (
    id               UUID PRIMARY KEY,
    session_id       UUID        NOT NULL REFERENCES game_session (id) ON DELETE CASCADE,
    question_id      VARCHAR(16) NOT NULL REFERENCES question (id),
    round_number     INT         NOT NULL,
    status           VARCHAR(20) NOT NULL,
    winner_player_id UUID,
    started_at       TIMESTAMPTZ NOT NULL,
    completed_at     TIMESTAMPTZ,
    CONSTRAINT ux_game_round_number UNIQUE (session_id, round_number)
);

CREATE TABLE bid (
    id           UUID PRIMARY KEY,
    round_id     UUID        NOT NULL REFERENCES game_round (id) ON DELETE CASCADE,
    player_id    UUID        NOT NULL REFERENCES room_player (id) ON DELETE CASCADE,
    amount       INT         NOT NULL,
    status       VARCHAR(20) NOT NULL,
    submitted_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ux_bid_round_player UNIQUE (round_id, player_id)
);

CREATE TABLE answer (
    id               UUID PRIMARY KEY,
    round_id         UUID         NOT NULL REFERENCES game_round (id) ON DELETE CASCADE,
    player_id        UUID         NOT NULL REFERENCES room_player (id) ON DELETE CASCADE,
    submitted_answer VARCHAR(200),
    is_correct       BOOLEAN      NOT NULL,
    coin_delta       INT          NOT NULL,
    via_steal        BOOLEAN      NOT NULL DEFAULT FALSE,
    submitted_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ux_answer_round_player UNIQUE (round_id, player_id)
);

CREATE TABLE power_usage (
    id         UUID PRIMARY KEY,
    round_id   UUID        NOT NULL REFERENCES game_round (id) ON DELETE CASCADE,
    player_id  UUID        NOT NULL REFERENCES room_player (id) ON DELETE CASCADE,
    power_type VARCHAR(20) NOT NULL,
    used_at    TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_power_usage_round ON power_usage (round_id);

CREATE TABLE chat_message (
    id         UUID PRIMARY KEY,
    room_id    UUID         NOT NULL REFERENCES game_room (id) ON DELETE CASCADE,
    player_id  UUID         NOT NULL REFERENCES room_player (id) ON DELETE CASCADE,
    message    VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX ix_chat_message_room_time ON chat_message (room_id, created_at);

CREATE TABLE leaderboard_entry (
    id          UUID PRIMARY KEY,
    session_id  UUID NOT NULL REFERENCES game_session (id) ON DELETE CASCADE,
    player_id   UUID NOT NULL REFERENCES room_player (id) ON DELETE CASCADE,
    final_coins INT  NOT NULL,
    rank        INT  NOT NULL,
    CONSTRAINT ux_leaderboard_session_player UNIQUE (session_id, player_id)
);
CREATE INDEX ix_leaderboard_session ON leaderboard_entry (session_id);
