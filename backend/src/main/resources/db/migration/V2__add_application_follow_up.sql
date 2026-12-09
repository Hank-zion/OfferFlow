ALTER TABLE applications
    ADD COLUMN next_action VARCHAR(200) NULL AFTER note,
    ADD COLUMN next_action_at DATE NULL AFTER next_action;

CREATE INDEX idx_applications_user_next_action ON applications (user_id, next_action_at);
