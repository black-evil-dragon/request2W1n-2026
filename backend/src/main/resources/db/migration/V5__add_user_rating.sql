-- =====================================================================
-- V5: рейтинг Эло
--   users.rating — текущий рейтинг игрока, считается в GameService.finish()
--   только для ONLINE-партий. Стартовое значение — 1000.
--   Индекс нужен лидерборду (топ-20 по убыванию) и сортировке лобби.
-- =====================================================================

ALTER TABLE users ADD COLUMN IF NOT EXISTS rating INTEGER NOT NULL DEFAULT 1000;

ALTER TABLE users
    ADD CONSTRAINT ck_users_rating CHECK (rating >= 0);

CREATE INDEX IF NOT EXISTS idx_users_rating ON users (rating DESC);