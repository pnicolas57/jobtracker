-- =====================================================================
-- V3__offers.sql — Module Offres (recherche d'emploi), V1
-- =====================================================================
-- Module séparé du CV : il lit un projet de CV (critères de recherche),
-- les tables du CV ne dépendent jamais de celles-ci.
--   job_search : une recherche = un CV + des critères (JSONB)
--   job_offer  : offres importées (V1 : recherche web par Claude, JSON collé)
-- =====================================================================

CREATE TABLE job_search (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    -- Le CV d'origine peut être supprimé : la recherche est conservée sans CV
    project_id  BIGINT       REFERENCES cv_project(id) ON DELETE SET NULL,
    criteria    JSONB        NOT NULL,
    version     INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE job_offer (
    id                   BIGSERIAL PRIMARY KEY,
    -- Recherche d'origine ; supprimer une recherche conserve ses offres
    search_id            BIGINT       REFERENCES job_search(id) ON DELETE SET NULL,
    source               VARCHAR(30)  NOT NULL,
    title                TEXT         NOT NULL,
    company              TEXT,
    location             TEXT,
    contract_type        VARCHAR(20),
    remote               TEXT,
    salary_min           INTEGER,
    salary_max           INTEGER,
    salary_text          TEXT,
    -- Liste séparée par « ; » (voir StringListConverter)
    technologies         TEXT,
    experience_required  TEXT,
    summary              TEXT,
    url                  TEXT,
    site                 TEXT,
    published_on         DATE,
    match_score          SMALLINT     CHECK (match_score BETWEEN 0 AND 100),
    match_reason         TEXT,
    to_verify            BOOLEAN      NOT NULL DEFAULT FALSE,
    verify_note          TEXT,
    status               VARCHAR(20)  NOT NULL DEFAULT 'SPOTTED',
    priority             CHAR(1)      CHECK (priority IN ('A', 'B', 'C')),
    notes                TEXT,
    -- Clé de dédoublonnage : URL normalisée, ou entreprise|titre|lieu (voir DedupKeys)
    dedup_key            VARCHAR(1000) NOT NULL,
    -- Objet JSON reçu, tel quel (traçabilité)
    raw                  JSONB,
    version              INTEGER      NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_job_offer_dedup UNIQUE (dedup_key)
);

CREATE INDEX ix_job_offer_search ON job_offer(search_id);
CREATE INDEX ix_job_offer_created ON job_offer(created_at DESC);
