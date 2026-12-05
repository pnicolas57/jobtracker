-- =====================================================================
-- V4__mail.sql — Module Offres : relève des mails d'alerte (IMAP)
-- =====================================================================
--   mail_account : boîte mail lue en IMAP (n'importe quel fournisseur).
--                  Le mot de passe est chiffré par l'application (AES-GCM,
--                  clé APP_ENCRYPTION_KEY) : jamais en clair en base.
--   mail_message : mails d'alerte relevés (texte nettoyé), à transformer
--                  en offres par Claude (« IA manuelle »).
-- =====================================================================

CREATE TABLE mail_account (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    host             VARCHAR(255) NOT NULL,
    port             INTEGER      NOT NULL CHECK (port BETWEEN 1 AND 65535),
    ssl              BOOLEAN      NOT NULL DEFAULT TRUE,
    username         VARCHAR(255) NOT NULL,
    password_enc     TEXT         NOT NULL,
    folder           VARCHAR(255) NOT NULL DEFAULT 'INBOX',
    -- Expéditeurs surveillés (adresses ou domaines), séparés par « ; » ; vide = tous
    sender_filter    TEXT,
    -- Position de la dernière relève (UID IMAP) : seuls les nouveaux mails sont lus
    uid_validity     BIGINT,
    last_uid         BIGINT,
    last_fetch_at    TIMESTAMPTZ,
    last_error       TEXT,
    version          INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_mail_account_name UNIQUE (name)
);

CREATE TABLE mail_message (
    id            BIGSERIAL PRIMARY KEY,
    account_id    BIGINT       NOT NULL REFERENCES mail_account(id) ON DELETE CASCADE,
    -- En-tête Message-ID, sinon « uid:<validity>:<uid> » : évite de relever deux fois le même mail
    dedup_key     VARCHAR(1000) NOT NULL,
    sender        TEXT,
    subject       TEXT,
    received_at   TIMESTAMPTZ,
    body          TEXT         NOT NULL,
    -- PENDING (à traiter), PROCESSED (offres extraites), IGNORED
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    version       INTEGER      NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_mail_message UNIQUE (account_id, dedup_key)
);

CREATE INDEX ix_mail_message_status ON mail_message(status, received_at);

-- Mail d'alerte d'où vient une offre (traçabilité)
ALTER TABLE job_offer ADD COLUMN mail_message_id BIGINT REFERENCES mail_message(id) ON DELETE SET NULL;
