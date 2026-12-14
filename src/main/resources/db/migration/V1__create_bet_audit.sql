CREATE TABLE audit.bet_audit (
    id          BIGSERIAL   PRIMARY KEY,
    event_id    UUID        NOT NULL UNIQUE,
    bet_id      UUID        NOT NULL,
    event_type  VARCHAR(20) NOT NULL,
    payload     JSONB       NOT NULL,
    recorded_at TIMESTAMP   DEFAULT NOW()
);

CREATE INDEX idx_bet_audit_bet_id ON audit.bet_audit (bet_id);

-- The audit log is append-only: any attempt to change or remove rows fails.
CREATE FUNCTION audit.reject_bet_audit_change() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'audit.bet_audit is append-only: % is not allowed', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER bet_audit_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON audit.bet_audit
    FOR EACH STATEMENT
    EXECUTE FUNCTION audit.reject_bet_audit_change();
