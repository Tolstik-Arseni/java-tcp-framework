-- Миграция предыдущей схемы CRM. Применяется вручную после резервного копирования.
-- Если сделки уже существуют, до запуска необходимо добавить deal.created_at и
-- заполнить его достоверной датой создания каждой сделки. Иначе миграция
-- отменится: подстановка текущего времени исказила бы аналитику.
BEGIN;

CREATE TABLE IF NOT EXISTS user_session (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES crm_user(id),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_user_session_user ON user_session(user_id);
CREATE INDEX IF NOT EXISTS idx_customer_name_normalized ON customer(lower(trim(name) COLLATE "und-x-icu"));
CREATE INDEX IF NOT EXISTS idx_customer_domain_normalized ON customer(lower(trim(domain) COLLATE "und-x-icu"));
CREATE INDEX IF NOT EXISTS idx_contact_email_normalized ON contact_person(lower(trim(email) COLLATE "und-x-icu"));
CREATE INDEX IF NOT EXISTS idx_contact_phone_digits ON contact_person(regexp_replace(phone, '[^0-9]', '', 'g'));
CREATE INDEX IF NOT EXISTS idx_lead_name_normalized ON lead(lower(trim(organization_name) COLLATE "und-x-icu"));
CREATE INDEX IF NOT EXISTS idx_lead_email_normalized ON lead(lower(trim(email) COLLATE "und-x-icu"));
CREATE INDEX IF NOT EXISTS idx_lead_domain_normalized ON lead(split_part(lower(trim(email) COLLATE "und-x-icu"), '@', 2));
CREATE INDEX IF NOT EXISTS idx_lead_phone_digits ON lead(regexp_replace(phone, '[^0-9]', '', 'g'));

ALTER TABLE customer ADD COLUMN IF NOT EXISTS archived BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE deal ADD COLUMN IF NOT EXISTS proposal_revision BIGINT NOT NULL DEFAULT 0;
ALTER TABLE deal ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM deal WHERE created_at IS NULL) THEN
        RAISE EXCEPTION 'Заполните deal.created_at достоверными датами существующих сделок перед миграцией';
    END IF;
END $$;

ALTER TABLE deal ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE deal ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE interaction ADD COLUMN IF NOT EXISTS proposal_revision BIGINT;
CREATE INDEX IF NOT EXISTS idx_interaction_deal_revision ON interaction(deal_id, outcome, proposal_revision);

CREATE TABLE IF NOT EXISTS task (
    id UUID PRIMARY KEY,
    author_id UUID NOT NULL REFERENCES crm_user(id),
    assignee_id UUID NOT NULL REFERENCES crm_user(id),
    lead_id UUID REFERENCES lead(id),
    customer_id UUID REFERENCES customer(id),
    deal_id UUID REFERENCES deal(id),
    title VARCHAR(200) NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    due_revision BIGINT NOT NULL DEFAULT 0,
    kind VARCHAR(24) NOT NULL DEFAULT 'GENERAL',
    priority VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL,
    result TEXT,
    cancel_reason TEXT,
    version BIGINT NOT NULL,
    CONSTRAINT ck_task_one_target CHECK (num_nonnulls(lead_id, customer_id, deal_id) = 1)
);
CREATE INDEX IF NOT EXISTS idx_task_customer_status ON task(customer_id, status);
CREATE INDEX IF NOT EXISTS idx_task_assignee_status_due ON task(assignee_id, status, due_at);

CREATE TABLE IF NOT EXISTS processed_request (
    request_id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES crm_user(id),
    command VARCHAR(100) NOT NULL,
    request_hash VARCHAR(128) NOT NULL,
    response TEXT,
    processed_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_processed_request_user ON processed_request(user_id);

COMMIT;
