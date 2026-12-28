-- Reset manuale della rotazione file per singoli studenti (con quorum 2 Rappresentanti + 1 Guardia).
-- NON cancella lo storico: salva marcatori (studente, data, ultima mappa pubblicata) che
-- limitano il calcolo delle file alle sole mappe successive al marcatore.
CREATE TABLE IF NOT EXISTS seat_rotation_reset_requests (
    id TEXT PRIMARY KEY,
    class_id TEXT NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    student_ids_json TEXT NOT NULL,
    reason TEXT NOT NULL DEFAULT '',
    requested_by TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_seat_rotation_reset_requests_class
    ON seat_rotation_reset_requests(class_id, status, created_at DESC);

CREATE TABLE IF NOT EXISTS seat_rotation_reset_approvals (
    request_id TEXT NOT NULL REFERENCES seat_rotation_reset_requests(id) ON DELETE CASCADE,
    user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role TEXT NOT NULL CHECK (role IN ('REPRESENTATIVE', 'SECURITY_GUARD')),
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (request_id, user_id)
);

CREATE TABLE IF NOT EXISTS seat_row_rotation_resets (
    id TEXT PRIMARY KEY,
    class_id TEXT NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    student_id TEXT NOT NULL,
    reset_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_map_id TEXT REFERENCES seat_map_history(id) ON DELETE SET NULL,
    last_map_published_at TEXT,
    request_id TEXT REFERENCES seat_rotation_reset_requests(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_seat_row_rotation_resets_class
    ON seat_row_rotation_resets(class_id, student_id, reset_at DESC);
