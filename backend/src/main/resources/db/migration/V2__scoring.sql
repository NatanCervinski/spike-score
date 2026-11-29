CREATE TABLE match_events (
    id BIGSERIAL PRIMARY KEY,
    match_id BIGINT NOT NULL REFERENCES matches (id),
    event_type VARCHAR(30) NOT NULL,
    payload VARCHAR(100),
    set_number SMALLINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    undone BOOLEAN NOT NULL DEFAULT false
);

CREATE INDEX idx_match_events_match ON match_events (match_id, undone, created_at);

ALTER TABLE matches ADD COLUMN rules_snapshot TEXT;

ALTER TABLE match_states
    ADD COLUMN sides_swapped BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN set_scores TEXT NOT NULL DEFAULT '[]';
