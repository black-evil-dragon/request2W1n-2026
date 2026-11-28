ALTER TABLE games
    ADD COLUMN bonus_points_count INT NOT NULL DEFAULT 0,
    ADD COLUMN bonus_points JSON NOT NULL DEFAULT ('[]');
