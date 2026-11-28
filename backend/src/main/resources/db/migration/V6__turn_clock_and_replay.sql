ALTER TABLE games
    ADD COLUMN turn_time VARCHAR(12) NOT NULL DEFAULT 'UNLIMITED',
    ADD COLUMN turn_deadline TIMESTAMP WITH TIME ZONE,
    ADD COLUMN left_by VARCHAR(8),
    ADD COLUMN replay_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN turn_number INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_game_turn_time CHECK (turn_time IN ('UNLIMITED', 'FAST', 'STANDARD', 'LONG')),
    ADD CONSTRAINT ck_game_left_by CHECK (left_by IN ('BLACK', 'RED')),
    ADD CONSTRAINT ck_game_turn_number CHECK (turn_number >= 0);

CREATE INDEX idx_games_due_turn ON games (turn_deadline, id)
    WHERE status = 'IN_PROGRESS' AND turn_deadline IS NOT NULL;

CREATE TABLE game_turns (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game_id BIGINT NOT NULL REFERENCES games (id) ON DELETE CASCADE,
    turn_number INTEGER NOT NULL CHECK (turn_number > 0),
    actor VARCHAR(8) NOT NULL CHECK (actor IN ('BLACK', 'RED')),
    next_turn VARCHAR(8) NOT NULL CHECK (next_turn IN ('BLACK', 'RED')),
    wall_area DOUBLE PRECISION,
    black_score DOUBLE PRECISION NOT NULL,
    red_score DOUBLE PRECISION NOT NULL,
    board_state JSONB NOT NULL,
    UNIQUE (game_id, turn_number)
);
