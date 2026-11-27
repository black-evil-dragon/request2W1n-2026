CREATE TABLE player_rating (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    rating INTEGER NOT NULL DEFAULT 1000,
    played INTEGER NOT NULL DEFAULT 0 CHECK (played >= 0)
);

INSERT INTO player_rating (user_id) SELECT id FROM users;

CREATE TABLE ranked_queue_lock (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    next_position BIGINT NOT NULL DEFAULT 0,
    front_position BIGINT NOT NULL DEFAULT 0,
    revision BIGINT NOT NULL DEFAULT 0
);
INSERT INTO ranked_queue_lock (id) VALUES (1);

CREATE TABLE ranked_match (
    id UUID PRIMARY KEY,
    room_id UUID NOT NULL UNIQUE,
    first_player_id BIGINT NOT NULL REFERENCES users(id),
    second_player_id BIGINT NOT NULL REFERENCES users(id),
    status VARCHAR(32) NOT NULL CHECK (status IN ('AWAITING_ACCEPTANCE', 'ACTIVE', 'FINISHED', 'CANCELLED')),
    first_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    second_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    first_rating INTEGER,
    second_rating INTEGER,
    winner_id BIGINT REFERENCES users(id),
    abandoned_by BIGINT REFERENCES users(id),
    first_area DOUBLE PRECISION,
    second_area DOUBLE PRECISION,
    first_delta INTEGER,
    second_delta INTEGER,
    finish_reason VARCHAR(32),
    finished_at TIMESTAMP WITH TIME ZONE,
    CHECK (first_player_id <> second_player_id),
    CHECK (winner_id IS NULL OR winner_id IN (first_player_id, second_player_id)),
    CHECK (abandoned_by IS NULL OR abandoned_by IN (first_player_id, second_player_id))
);
CREATE INDEX idx_ranked_match_first_history ON ranked_match(first_player_id, finished_at DESC);
CREATE INDEX idx_ranked_match_second_history ON ranked_match(second_player_id, finished_at DESC);
CREATE INDEX idx_ranked_match_status ON ranked_match(status);

CREATE TABLE ranked_ticket (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(32) NOT NULL DEFAULT 'IDLE' CHECK (status IN ('IDLE', 'SEARCHING', 'FOUND', 'ACTIVE')),
    room_id UUID,
    match_id UUID REFERENCES ranked_match(id),
    queue_position BIGINT NOT NULL DEFAULT 0,
    queued_at TIMESTAMP WITH TIME ZONE,
    seen_at TIMESTAMP WITH TIME ZONE,
    blocked_until TIMESTAMP WITH TIME ZONE,
    notice VARCHAR(255)
);
CREATE INDEX idx_ranked_ticket_queue ON ranked_ticket(status, queue_position);
