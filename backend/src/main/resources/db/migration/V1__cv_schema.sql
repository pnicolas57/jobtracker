-- =====================================================================
-- V1__cv_schema.sql — Schéma du module CV (PostgreSQL 16+, Flyway)
-- =====================================================================
-- Conventions communes à toutes les tables de contenu :
--   display_order : ordre d'affichage dans le CV
--   active        : l'élément est-il affiché par défaut ?
--   tags          : mots-clés libres pour cibler un CV (backend, lead, cloud...)
--   version       : verrouillage optimiste (@Version JPA)
--   created_at / updated_at : audit
-- Textes riches : Markdown minimal (**gras** uniquement), converti en HTML
-- par le moteur de template. Ex : "**Sécurisation :** Intégration Veracode..."
-- =====================================================================

-- ---------------------------------------------------------------------
-- PERSON : identité, indépendante de la langue
-- ---------------------------------------------------------------------
CREATE TABLE person (
    id                  BIGSERIAL PRIMARY KEY,
    first_name          VARCHAR(100) NOT NULL,
    last_name           VARCHAR(100) NOT NULL,
    email               VARCHAR(255),
    phone               VARCHAR(30),
    city                VARCHAR(100),
    linkedin_url        VARCHAR(500),
    github_url          VARCHAR(500),
    website_url         VARCHAR(500),
    photo               BYTEA,
    photo_content_type  VARCHAR(50),
    version             INTEGER      NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- PROFILE : le contenu du CV dans une langue donnée.
-- Un profil FR et un profil EN = deux jeux de données complets
-- (la traduction pourra être faite par Claude à partir du profil FR).
-- ---------------------------------------------------------------------
CREATE TABLE profile (
    id              BIGSERIAL PRIMARY KEY,
    person_id       BIGINT       NOT NULL REFERENCES person(id) ON DELETE CASCADE,
    language        CHAR(2)      NOT NULL DEFAULT 'fr',     -- ISO 639-1
    label           VARCHAR(100) NOT NULL,                  -- "CV principal FR"
    headline        VARCHAR(200) NOT NULL,                  -- "TECH LEAD / EXPERT JAVA SENIOR"
    summary         TEXT,                                   -- accroche (markdown **gras**)
    availability    VARCHAR(200),                           -- "Disponible immédiatement"
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_profile_person_label UNIQUE (person_id, label)
);

-- Un seul profil par défaut par personne
CREATE UNIQUE INDEX uk_profile_default ON profile(person_id) WHERE is_default;

-- ---------------------------------------------------------------------
-- COMPÉTENCES : catégories (barre latérale) et compétences
-- ---------------------------------------------------------------------
CREATE TABLE skill_category (
    id              BIGSERIAL PRIMARY KEY,
    profile_id      BIGINT       NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
    name            VARCHAR(100) NOT NULL,                  -- "Technologies Core"
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_skill_category UNIQUE (profile_id, name)
);

CREATE TABLE skill (
    id              BIGSERIAL PRIMARY KEY,
    category_id     BIGINT       NOT NULL REFERENCES skill_category(id) ON DELETE CASCADE,
    name            VARCHAR(150) NOT NULL,                  -- "Spring Boot/Cloud"
    level           SMALLINT     CHECK (level BETWEEN 1 AND 5),  -- optionnel
    tags            TEXT[]       NOT NULL DEFAULT '{}',
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- LANGUES PARLÉES
-- ---------------------------------------------------------------------
CREATE TABLE spoken_language (
    id              BIGSERIAL PRIMARY KEY,
    profile_id      BIGINT       NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
    name            VARCHAR(50)  NOT NULL,                  -- "Anglais"
    level_label     VARCHAR(50)  NOT NULL,                  -- "courant"
    cefr_level      VARCHAR(2)   CHECK (cefr_level IN ('A1','A2','B1','B2','C1','C2')),
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- EXPÉRIENCES PROFESSIONNELLES
-- h2 = job_title - company
-- h3 = location - team_name (team_size pers.) – context
-- ---------------------------------------------------------------------
CREATE TABLE experience (
    id              BIGSERIAL PRIMARY KEY,
    profile_id      BIGINT       NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
    job_title       VARCHAR(150) NOT NULL,                  -- "TECH LEAD JAVA"
    company         VARCHAR(150) NOT NULL,                  -- "SOCIÉTÉ GÉNÉRALE"
    location        VARCHAR(100),                           -- "Val de Fontenay"
    team_name       VARCHAR(200),                           -- "Services Banque en Ligne"
    team_size       SMALLINT     CHECK (team_size > 0),     -- 12
    context         VARCHAR(200),                           -- "Éditeur logiciel financier"
    contract_type   VARCHAR(20)  CHECK (contract_type IN ('CDI','CDD','FREELANCE','CONSULTANT','INTERNSHIP')),
    start_date      DATE         NOT NULL,                  -- 1er du mois
    end_date        DATE,                                   -- NULL = poste actuel
    tags            TEXT[]       NOT NULL DEFAULT '{}',
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_experience_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

-- Une puce de réalisation dans une expérience
CREATE TABLE experience_item (
    id              BIGSERIAL PRIMARY KEY,
    experience_id   BIGINT       NOT NULL REFERENCES experience(id) ON DELETE CASCADE,
    content         TEXT         NOT NULL,                  -- "**Migration technique :** Weblogic/Java6 → JBoss/Java8..."
    tags            TEXT[]       NOT NULL DEFAULT '{}',
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- FORMATIONS ET CERTIFICATIONS
-- h2 = title - institution ; h3 = description
-- ---------------------------------------------------------------------
CREATE TABLE education (
    id              BIGSERIAL PRIMARY KEY,
    profile_id      BIGINT       NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
    type            VARCHAR(20)  NOT NULL DEFAULT 'DIPLOMA'
                    CHECK (type IN ('DIPLOMA','CERTIFICATION','TRAINING')),
    title           VARCHAR(200) NOT NULL,                  -- "DIPLÔME D'INGÉNIEUR"
    institution     VARCHAR(200),                           -- "ISEN LILLE"
    description     VARCHAR(500),                           -- "Spécialisation Informatique et Systèmes (Bac+5)"
    start_date      DATE,
    end_date        DATE,                                   -- date d'obtention
    date_precision  VARCHAR(5)   NOT NULL DEFAULT 'YEAR' CHECK (date_precision IN ('YEAR','MONTH')),
    tags            TEXT[]       NOT NULL DEFAULT '{}',
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    version         INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- INDEX
-- ---------------------------------------------------------------------
CREATE INDEX ix_profile_person        ON profile(person_id);
CREATE INDEX ix_skill_category_prof   ON skill_category(profile_id);
CREATE INDEX ix_skill_category        ON skill(category_id);
CREATE INDEX ix_spoken_lang_profile   ON spoken_language(profile_id);
CREATE INDEX ix_experience_profile    ON experience(profile_id);
CREATE INDEX ix_exp_item_experience   ON experience_item(experience_id);
CREATE INDEX ix_education_profile     ON education(profile_id);

CREATE INDEX ix_skill_tags            ON skill           USING GIN (tags);
CREATE INDEX ix_experience_tags       ON experience      USING GIN (tags);
CREATE INDEX ix_exp_item_tags         ON experience_item USING GIN (tags);
CREATE INDEX ix_education_tags        ON education       USING GIN (tags);
