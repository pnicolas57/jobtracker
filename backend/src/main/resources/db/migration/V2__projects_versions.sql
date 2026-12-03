-- =====================================================================
-- V2__projects_versions.sql — Projets de CV et versions de contenu
-- =====================================================================
-- Un projet = un nom + le PDF source (optionnel) + un contenu de CV courant
-- (tables V1, rattachées par person.project_id) + des versions figées (JSONB).
-- =====================================================================

CREATE TABLE cv_project (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(150) NOT NULL,
    source_pdf       BYTEA,
    source_pdf_name  VARCHAR(255),
    version          INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_cv_project_name UNIQUE (name)
);

-- Contenu courant : une personne (et ses profils) par projet.
-- La suppression d'un projet supprime son contenu (cascade person → profile → ...).
ALTER TABLE person ADD COLUMN project_id BIGINT REFERENCES cv_project(id) ON DELETE CASCADE;
CREATE UNIQUE INDEX uk_person_project ON person(project_id);

-- Versions : instantané complet au format cv.json (+ photo du moment).
CREATE TABLE cv_version (
    id                  BIGSERIAL PRIMARY KEY,
    project_id          BIGINT       NOT NULL REFERENCES cv_project(id) ON DELETE CASCADE,
    label               VARCHAR(150) NOT NULL,
    content             JSONB        NOT NULL,
    photo               BYTEA,
    photo_content_type  VARCHAR(50),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_cv_version_project ON cv_version(project_id, created_at DESC);
