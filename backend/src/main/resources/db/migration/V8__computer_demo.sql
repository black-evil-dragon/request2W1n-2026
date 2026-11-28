ALTER TABLE games
    ADD COLUMN black_bot_difficulty VARCHAR(8),
    DROP CONSTRAINT ck_games_mode,
    DROP CONSTRAINT ck_games_bot_difficulty;

ALTER TABLE games
    ADD CONSTRAINT ck_games_mode CHECK (mode IN ('LOCAL', 'ONLINE', 'BOT', 'DEMO')),
    ADD CONSTRAINT ck_games_bot_difficulty CHECK (
        (mode = 'BOT' AND bot_difficulty IS NOT NULL AND black_bot_difficulty IS NULL)
        OR (mode = 'DEMO' AND bot_difficulty IS NOT NULL AND black_bot_difficulty IS NOT NULL)
        OR (mode IN ('LOCAL', 'ONLINE') AND bot_difficulty IS NULL AND black_bot_difficulty IS NULL)
    ),
    ADD CONSTRAINT ck_games_bot_values CHECK (
        bot_difficulty IN ('EASY', 'MEDIUM', 'MAX')
        AND black_bot_difficulty IN ('EASY', 'MEDIUM', 'MAX')
    );
