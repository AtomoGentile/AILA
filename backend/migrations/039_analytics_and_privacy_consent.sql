-- Consenso versionato all'informativa sulla privacy e analytics privacy-first di sviluppo.
-- Nessun orario preciso (solo giorno YYYY-MM-DD), nessun IP, nessun contenuto, nessun user_id in chiaro
-- nelle tabelle di analytics (solo HMAC-SHA256 con JWT_SECRET).

ALTER TABLE users ADD COLUMN privacy_accepted_version TEXT;
ALTER TABLE users ADD COLUMN privacy_accepted_at DATETIME;
ALTER TABLE users ADD COLUMN analytics_opt_out INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN analytics_admin_excluded INTEGER NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS analytics_daily_presence (
    day TEXT NOT NULL,
    anon_id TEXT NOT NULL,
    platform TEXT NOT NULL CHECK (platform IN ('android', 'ios', 'pwa')),
    app_version TEXT NOT NULL,
    PRIMARY KEY (day, anon_id)
);
CREATE INDEX IF NOT EXISTS idx_analytics_presence_day ON analytics_daily_presence(day);
CREATE INDEX IF NOT EXISTS idx_analytics_presence_anon_day ON analytics_daily_presence(anon_id, day);

CREATE TABLE IF NOT EXISTS analytics_daily_sections (
    day TEXT NOT NULL,
    anon_id TEXT NOT NULL,
    section TEXT NOT NULL CHECK (section IN ('circolari', 'calendario', 'bacheca', 'mappa', 'gita', 'forum', 'sondaggi', 'ai')),
    opens INTEGER NOT NULL DEFAULT 1,
    PRIMARY KEY (day, anon_id, section)
);
CREATE INDEX IF NOT EXISTS idx_analytics_sections_day ON analytics_daily_sections(day);

CREATE TABLE IF NOT EXISTS analytics_daily_counters (
    day TEXT NOT NULL,
    metric TEXT NOT NULL,
    platform TEXT NOT NULL CHECK (platform IN ('android', 'ios', 'pwa', 'server')),
    count INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (day, metric, platform)
);
CREATE INDEX IF NOT EXISTS idx_analytics_counters_day ON analytics_daily_counters(day);
