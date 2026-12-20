-- ÜYE 4 — Veritabanı şeması (Faz 1)
--
-- Bu dosya, ekip dokümanındaki "Kargoroo Backend Veritabanı Şeması" belgesinin
-- Faz 1 kısmıdır. Flyway uygulama her açıldığında çalıştırılmamış migration
-- dosyalarını sırayla uygular. Bu dosyayı sonradan değiştirmeyin; yeni değişiklik
-- için V2__... adında yeni bir dosya açın.
--
-- Önemli fikir: iş kurallarının bir kısmını sadece Kotlin koduna bırakmadık,
-- veritabanına da yazdık (UNIQUE, CHECK, bileşik yabancı anahtar). Kodda bir hata
-- olsa bile veritabanı hatalı kaydı kabul etmez.

CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE students (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    student_number   text   NOT NULL UNIQUE,
    university_email citext NOT NULL UNIQUE,
    first_name       text   NOT NULL,
    last_name        text   NOT NULL,
    password_hash    text,                      -- demo giriş için; SSO'ya geçilirse boş kalır
    external_subject text   UNIQUE,             -- SSO'dan gelecek kimlik
    is_eligible      boolean NOT NULL DEFAULT false,  -- false ise talep/teklif açamaz (403)
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE carriers (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       text NOT NULL UNIQUE,
    is_enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE pickup_requests (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id uuid NOT NULL REFERENCES students (id),
    carrier_id uuid NOT NULL REFERENCES carriers (id),
    status     text NOT NULL DEFAULT 'OPEN'
               CHECK (status IN ('OPEN', 'MATCHED', 'CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    -- matches tablosundaki bileşik yabancı anahtar bu üçlüye bağlanır.
    UNIQUE (id, carrier_id, student_id)
);

CREATE TABLE help_offers (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id uuid NOT NULL REFERENCES students (id),
    carrier_id uuid NOT NULL REFERENCES carriers (id),
    status     text NOT NULL DEFAULT 'OPEN'
               CHECK (status IN ('OPEN', 'MATCHED', 'CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (id, carrier_id, student_id)
);

CREATE TABLE matches (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    -- UNIQUE: aynı talep veya aynı teklif ikinci kez eşleşemez.
    request_id   uuid NOT NULL UNIQUE,
    offer_id     uuid NOT NULL UNIQUE,
    carrier_id   uuid NOT NULL,
    requester_id uuid NOT NULL,
    helper_id    uuid NOT NULL,
    status       text NOT NULL DEFAULT 'MATCHED'
                 CHECK (status IN ('MATCHED', 'COLLECTED', 'DELIVERED', 'CANCELLED')),
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    -- Kimse kendi teklifiyle eşleşemez.
    CHECK (requester_id <> helper_id),
    -- Bileşik yabancı anahtarlar: eşleşmedeki firma ve öğrenci bilgisi, talep ve
    -- teklif kaydındakiyle birebir aynı olmak zorunda. Yani iki tarafın firması
    -- farklı olan bir eşleşme veritabanına yazılamaz.
    FOREIGN KEY (request_id, carrier_id, requester_id)
        REFERENCES pickup_requests (id, carrier_id, student_id),
    FOREIGN KEY (offer_id, carrier_id, helper_id)
        REFERENCES help_offers (id, carrier_id, student_id)
);

-- Aynı oluşturma isteğinin tekrar gönderilmesinde çift kayıt olmasın diye.
CREATE TABLE idempotency_keys (
    student_id  uuid NOT NULL REFERENCES students (id),
    operation   text NOT NULL
                CHECK (operation IN ('CREATE_PICKUP_REQUEST', 'CREATE_HELP_OFFER')),
    key         uuid NOT NULL,
    carrier_id  uuid NOT NULL REFERENCES carriers (id),
    resource_id uuid NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    expires_at  timestamptz NOT NULL,
    PRIMARY KEY (student_id, operation, key)
);

-- Eşleşme sırasında "bu firmadaki en eski açık kayıt" sorgusunu hızlandırır.
CREATE INDEX pickup_requests_open_idx ON pickup_requests (carrier_id, created_at) WHERE status = 'OPEN';
CREATE INDEX help_offers_open_idx     ON help_offers     (carrier_id, created_at) WHERE status = 'OPEN';
CREATE INDEX pickup_requests_student_idx ON pickup_requests (student_id);
CREATE INDEX help_offers_student_idx     ON help_offers (student_id);
CREATE INDEX matches_requester_idx ON matches (requester_id);
CREATE INDEX matches_helper_idx    ON matches (helper_id);
CREATE INDEX idempotency_keys_expires_idx ON idempotency_keys (expires_at);
