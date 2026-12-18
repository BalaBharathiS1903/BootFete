-- Additive upgrade. Existing events remain in progress, with no custom fields.
ALTER TABLE events ADD COLUMN completed_at DATETIME(6) NULL;
ALTER TABLE events ADD COLUMN registration_form TEXT NULL;
ALTER TABLE registrations ADD COLUMN form_answers TEXT NULL;
ALTER TABLE registrations ADD COLUMN prelims_score INT NULL;
ALTER TABLE registrations ADD COLUMN finals_score INT NULL;
ALTER TABLE registrations ADD COLUMN winner_place INT NULL;
ALTER TABLE registrations ADD CONSTRAINT uk_event_winner_place UNIQUE (event_id, winner_place);
