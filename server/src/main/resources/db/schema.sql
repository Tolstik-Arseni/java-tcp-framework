-- Выполняется один раз в пустой схеме PostgreSQL. Hibernate использует validate.
CREATE TABLE crm_user (
    id UUID PRIMARY KEY,
    login VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    role VARCHAR(24) NOT NULL,
    active BOOLEAN NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE customer (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES crm_user(id),
    name VARCHAR(200) NOT NULL,
    industry VARCHAR(100),
    domain VARCHAR(253),
    version BIGINT NOT NULL
);
CREATE INDEX idx_customer_owner ON customer(owner_id);

CREATE TABLE contact_person (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES customer(id),
    full_name VARCHAR(160) NOT NULL,
    phone VARCHAR(32),
    email VARCHAR(254),
    position VARCHAR(160),
    is_primary BOOLEAN NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uq_contact_customer_id UNIQUE (customer_id, id)
);
CREATE INDEX idx_contact_customer ON contact_person(customer_id);
CREATE UNIQUE INDEX uq_contact_primary_per_customer ON contact_person(customer_id) WHERE is_primary = TRUE;

CREATE TABLE lead (
    id UUID PRIMARY KEY,
    owner_id UUID REFERENCES crm_user(id),
    organization_name VARCHAR(200) NOT NULL,
    contact_name VARCHAR(160) NOT NULL,
    phone VARCHAR(32),
    email VARCHAR(254),
    source VARCHAR(32) NOT NULL,
    need TEXT NOT NULL,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    converted_customer_id UUID REFERENCES customer(id),
    converted_deal_id UUID UNIQUE,
    version BIGINT NOT NULL
);
CREATE INDEX idx_lead_owner_status ON lead(owner_id, status);

CREATE TABLE service_offering (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    base_price NUMERIC(14, 2) NOT NULL,
    active BOOLEAN NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE deal (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES customer(id),
    owner_id UUID NOT NULL REFERENCES crm_user(id),
    lead_id UUID CONSTRAINT uq_deal_lead UNIQUE REFERENCES lead(id),
    contact_id UUID,
    title VARCHAR(200) NOT NULL,
    stage VARCHAR(24) NOT NULL,
    planned_close DATE,
    closed_at TIMESTAMPTZ,
    final_amount NUMERIC(14, 2),
    loss_reason TEXT,
    version BIGINT NOT NULL,
    CONSTRAINT fk_deal_contact_customer FOREIGN KEY (customer_id, contact_id)
        REFERENCES contact_person(customer_id, id)
);
CREATE INDEX idx_deal_owner_stage ON deal(owner_id, stage);
CREATE INDEX idx_deal_customer ON deal(customer_id);
CREATE INDEX idx_deal_contact ON deal(contact_id);
CREATE INDEX idx_deal_planned_close ON deal(planned_close);
ALTER TABLE lead ADD CONSTRAINT fk_lead_converted_deal FOREIGN KEY (converted_deal_id) REFERENCES deal(id);

CREATE TABLE deal_item (
    deal_id UUID NOT NULL REFERENCES deal(id),
    position_no INTEGER NOT NULL,
    service_id UUID NOT NULL REFERENCES service_offering(id),
    quantity NUMERIC(12, 2) NOT NULL CHECK (quantity > 0),
    agreed_price NUMERIC(14, 2) NOT NULL CHECK (agreed_price >= 0),
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL,
    PRIMARY KEY (deal_id, position_no)
);
CREATE INDEX idx_deal_item_service ON deal_item(service_id);

CREATE TABLE interaction (
    id UUID PRIMARY KEY,
    author_id UUID NOT NULL REFERENCES crm_user(id),
    lead_id UUID REFERENCES lead(id),
    customer_id UUID REFERENCES customer(id),
    deal_id UUID REFERENCES deal(id),
    type VARCHAR(24) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    description TEXT NOT NULL,
    result TEXT,
    version BIGINT NOT NULL,
    CONSTRAINT ck_interaction_one_target CHECK (
        (CASE WHEN lead_id IS NULL THEN 0 ELSE 1 END +
         CASE WHEN customer_id IS NULL THEN 0 ELSE 1 END +
         CASE WHEN deal_id IS NULL THEN 0 ELSE 1 END) = 1
    )
);
CREATE INDEX idx_interaction_deal_outcome ON interaction(deal_id, outcome);
CREATE INDEX idx_interaction_customer ON interaction(customer_id);
CREATE INDEX idx_interaction_lead ON interaction(lead_id);
CREATE INDEX idx_interaction_author ON interaction(author_id);

CREATE TABLE audit_log (
    id UUID PRIMARY KEY,
    actor_id UUID REFERENCES crm_user(id),
    object_type VARCHAR(40) NOT NULL,
    object_id UUID NOT NULL,
    operation VARCHAR(32) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    attribute VARCHAR(100),
    old_value TEXT,
    new_value TEXT
);
CREATE INDEX idx_audit_object ON audit_log(object_type, object_id);
CREATE INDEX idx_audit_actor ON audit_log(actor_id);

CREATE TABLE notification (
    id UUID PRIMARY KEY,
    recipient_id UUID NOT NULL REFERENCES crm_user(id),
    event_id UUID NOT NULL,
    type VARCHAR(24) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    is_read BOOLEAN NOT NULL,
    CONSTRAINT uq_notification_recipient_event UNIQUE (recipient_id, event_id)
);
CREATE INDEX idx_notification_recipient_read ON notification(recipient_id, is_read);
