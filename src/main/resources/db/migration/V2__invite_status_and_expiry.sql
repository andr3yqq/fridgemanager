-- Invite status was stored as an enum ordinal; store the name instead so reordering the enum is harmless.
ALTER TABLE fridge_invites DROP CONSTRAINT fridge_invites_status_check;
ALTER TABLE fridge_invites
    ALTER COLUMN status TYPE varchar(20)
        USING (CASE status WHEN 0 THEN 'INVITED' WHEN 1 THEN 'ACCEPTED' WHEN 2 THEN 'REJECTED' END);
ALTER TABLE fridge_invites ALTER COLUMN status SET NOT NULL;
ALTER TABLE fridge_invites
    ADD CONSTRAINT fridge_invites_status_check CHECK (status IN ('INVITED', 'ACCEPTED', 'REJECTED', 'EXPIRED'));

-- Invites expire.
ALTER TABLE fridge_invites ADD COLUMN created_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE fridge_invites ADD COLUMN expires_at timestamp(6) with time zone NOT NULL DEFAULT (now() + interval '7 days');
ALTER TABLE fridge_invites ALTER COLUMN created_at DROP DEFAULT;
ALTER TABLE fridge_invites ALTER COLUMN expires_at DROP DEFAULT;

ALTER TABLE fridge_invites ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE fridge_invites ALTER COLUMN invited_user_id SET NOT NULL;
ALTER TABLE fridge_invites ALTER COLUMN fridge_id SET NOT NULL;

CREATE INDEX idx_fridge_invites_invited_user ON fridge_invites (invited_user_id);
CREATE INDEX idx_fridge_invites_fridge ON fridge_invites (fridge_id);
-- At most one open invite per person and fridge, even under concurrent requests.
CREATE UNIQUE INDEX uq_fridge_invites_pending ON fridge_invites (fridge_id, invited_user_id) WHERE status = 'INVITED';
