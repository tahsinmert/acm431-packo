CREATE TABLE pickup_details (
    match_id uuid PRIMARY KEY REFERENCES matches(id) ON DELETE CASCADE,
    tracking_ciphertext bytea NOT NULL,
    pickup_ciphertext bytea NOT NULL,
    notes_ciphertext bytea,
    updated_at timestamptz NOT NULL DEFAULT now()
);
