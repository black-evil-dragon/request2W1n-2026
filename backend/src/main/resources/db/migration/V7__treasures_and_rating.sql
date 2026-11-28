ALTER TABLE games
    ADD COLUMN treasures JSONB NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE users
    ADD COLUMN rating INTEGER NOT NULL DEFAULT 1000,
    ADD CONSTRAINT ck_users_rating CHECK (rating >= 0);

CREATE INDEX idx_users_rating ON users (rating DESC, id);
