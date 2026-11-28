CREATE TABLE matches (
    id BIGSERIAL PRIMARY KEY,
    team_a_name VARCHAR(100) NOT NULL,
    team_b_name VARCHAR(100) NOT NULL,
    match_format SMALLINT NOT NULL DEFAULT 3,
    pin_hash VARCHAR(64) NOT NULL,
    spectator_code VARCHAR(8) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at TIMESTAMPTZ
);

CREATE TABLE match_states (
    match_id BIGINT PRIMARY KEY REFERENCES matches (id),
    current_set SMALLINT NOT NULL DEFAULT 1,
    score_a SMALLINT NOT NULL DEFAULT 0,
    score_b SMALLINT NOT NULL DEFAULT 0,
    sets_won_a SMALLINT NOT NULL DEFAULT 0,
    sets_won_b SMALLINT NOT NULL DEFAULT 0,
    timeouts_a SMALLINT NOT NULL DEFAULT 0,
    timeouts_b SMALLINT NOT NULL DEFAULT 0,
    serving_team VARCHAR(1)
);
