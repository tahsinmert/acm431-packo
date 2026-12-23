-- ÜYE 1: hesap, kredi, ceza ve başvuru tabloları.
-- Numara 10'dan başlar; V3-V9 diğer üyelerin migration'ları için boş bırakıldı.
ALTER TABLE students
    ADD COLUMN phone text,
    ADD COLUMN dorm text,
    ADD COLUMN notifications_enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN credits int NOT NULL DEFAULT 3 CHECK (credits >= 0),
    ADD COLUMN credit_bonus_until timestamptz;

CREATE TABLE refresh_tokens (
    token_hash text PRIMARY KEY,
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);

CREATE TABLE email_codes (
    student_id uuid NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    purpose    text NOT NULL CHECK (purpose IN ('VERIFY', 'RESET')),
    code_hash  text NOT NULL,
    attempts   int NOT NULL DEFAULT 0,
    expires_at timestamptz NOT NULL,
    PRIMARY KEY (student_id, purpose)
);

CREATE TABLE sanctions (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id uuid NOT NULL REFERENCES students (id),
    rule       text NOT NULL,
    action     text NOT NULL CHECK (action IN ('WARNING', 'PAUSE', 'SUSPEND', 'FREEZE', 'BAN')),
    created_at timestamptz NOT NULL DEFAULT now(),
    ends_at    timestamptz,
    revoked_at timestamptz
);

CREATE TABLE cases (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    type          text NOT NULL CHECK (type IN ('REPORT', 'APPEAL', 'CREDIT_EXCEPTION')),
    student_id    uuid NOT NULL REFERENCES students (id),
    other_id      uuid REFERENCES students (id),
    match_id      uuid REFERENCES matches (id),
    sanction_id   uuid REFERENCES sanctions (id),
    category      text,
    description   text NOT NULL,
    reply         text,
    reply_due     timestamptz,
    status        text NOT NULL DEFAULT 'UNDER_REVIEW'
                  CHECK (status IN ('UNDER_REVIEW', 'APPROVED', 'REJECTED')),
    decision_note text,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX cases_one_report_idx ON cases (student_id, match_id) WHERE type = 'REPORT';
CREATE UNIQUE INDEX cases_one_appeal_idx ON cases (sanction_id) WHERE type = 'APPEAL';
CREATE UNIQUE INDEX cases_one_open_exception_idx ON cases (student_id)
    WHERE type = 'CREDIT_EXCEPTION' AND status = 'UNDER_REVIEW';

-- Kredi iadesi veritabanında: teslim ve iptal kodunu kim yazarsa yazsın çalışır.
CREATE FUNCTION add_credit(sid uuid) RETURNS void LANGUAGE sql AS $$
    UPDATE students SET credits = GREATEST(credits, LEAST(credits + 1,
        CASE WHEN credit_bonus_until > now() THEN 5 ELSE 3 END)) WHERE id = sid;
$$;

CREATE FUNCTION credit_on_delivery() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN PERFORM add_credit(NEW.helper_id); RETURN NEW; END $$;
CREATE TRIGGER matches_delivered AFTER UPDATE OF status ON matches
    FOR EACH ROW WHEN (NEW.status = 'DELIVERED' AND OLD.status <> 'DELIVERED')
    EXECUTE FUNCTION credit_on_delivery();

CREATE FUNCTION credit_on_cancel() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN PERFORM add_credit(NEW.student_id); RETURN NEW; END $$;
CREATE TRIGGER requests_cancelled AFTER UPDATE OF status ON pickup_requests
    FOR EACH ROW WHEN (NEW.status = 'CANCELLED' AND OLD.status <> 'CANCELLED')
    EXECUTE FUNCTION credit_on_cancel();
