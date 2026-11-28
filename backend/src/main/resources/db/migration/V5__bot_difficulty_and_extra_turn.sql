ALTER TABLE games ADD COLUMN bot_difficulty VARCHAR(8);
ALTER TABLE games ADD COLUMN extra_turn BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE games DROP CONSTRAINT ck_games_mode;
ALTER TABLE games ADD CONSTRAINT ck_games_mode CHECK (mode IN ('LOCAL', 'ONLINE', 'BOT'));
ALTER TABLE games ADD CONSTRAINT ck_games_bot_difficulty CHECK (
    (mode = 'BOT' AND bot_difficulty IS NOT NULL AND bot_difficulty IN ('EASY', 'MEDIUM', 'MAX'))
    OR (mode <> 'BOT' AND bot_difficulty IS NULL)
);
