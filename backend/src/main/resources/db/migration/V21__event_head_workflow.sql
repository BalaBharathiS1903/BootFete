-- Preserve attribution for historical foreign keys without leaving sign-in accounts.
DROP TABLE committee_members;
DROP TABLE committees;
ALTER TABLE users DROP FOREIGN KEY fk_support_event;
ALTER TABLE users DROP COLUMN support_event_id;
ALTER TABLE users DROP FOREIGN KEY fk_users_role;
ALTER TABLE users MODIFY COLUMN role_id BIGINT NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id);
UPDATE users SET active=FALSE, role_id=NULL, otp_hash=NULL, otp_expires=NULL,
    username=CONCAT('retired-',id), email=CONCAT('retired-',id,'@invalid.invalid'),
    full_name='Former user', phone=NULL, staff_code=NULL, department=NULL, password_hash=NULL
WHERE role_id IN (SELECT id FROM roles WHERE name NOT IN ('ADMIN','EVENT_LEAD','STUDENT'));
DELETE FROM roles WHERE name NOT IN ('ADMIN','EVENT_LEAD','STUDENT');
UPDATE roles SET name='EVENT_HEAD' WHERE name='EVENT_LEAD';
UPDATE users SET token_version=token_version+1, otp_hash=NULL, otp_expires=NULL;

ALTER TABLE events ADD COLUMN staff_coordinator_name VARCHAR(200) NOT NULL DEFAULT 'To be confirmed';
ALTER TABLE events ADD COLUMN price INT NOT NULL DEFAULT 150;
ALTER TABLE events ADD CONSTRAINT ck_event_price CHECK (price >= 0);
UPDATE events SET staff_coordinator_name=LEFT(info_coordinator,200) WHERE info_coordinator IS NOT NULL AND info_coordinator <> '';
UPDATE events SET staff_coordinator_name='K. Mohamed Amanullah', info_head='Pramoth Kumar K' WHERE title='Debugging';
UPDATE events SET staff_coordinator_name='Dr. Florence Deepa. A', info_head='Joash E' WHERE title='Web Design';
UPDATE events SET staff_coordinator_name='Dr. B. Arputhamary', info_head='Arthi K' WHERE title='Quiz';
UPDATE events SET staff_coordinator_name='To be confirmed', info_head='To be confirmed' WHERE title='AI Event';
UPDATE events SET staff_coordinator_name='Dr. Pearly Charles', info_head='Nithika M' WHERE title='Software Contest';
UPDATE events SET staff_coordinator_name='Dr. M. S. Mythili', info_head='Anirudh' WHERE title='Connection';
UPDATE events SET staff_coordinator_name='Dr. H. B. Vincent Raj', info_head='Atchaya V' WHERE title='Marketing';
UPDATE events SET staff_coordinator_name='Dr. P. Thangaraju', info_head='Benjamin Raj R' WHERE title='Personality Contest';

ALTER TABLE events DROP FOREIGN KEY fk_events_staff_coord;
ALTER TABLE events DROP COLUMN staff_coordinator_user_id;
ALTER TABLE events DROP COLUMN info_organizers;
ALTER TABLE events DROP COLUMN info_coordinator;
ALTER TABLE events DROP COLUMN info_staff;
ALTER TABLE registrations DROP COLUMN sent_to_coordinator_at;
UPDATE registrations SET status='PENDING' WHERE status IN ('SENT_TO_COORDINATOR','AWAITING_ADMIN');
UPDATE student_event SET status='PENDING' WHERE status IN ('SENT_TO_COORDINATOR','AWAITING_ADMIN');

UPDATE messages SET archived=TRUE, recipient_scope='EVENT_HEAD'
 WHERE recipient_scope='STAFF_COORDINATOR' OR sender_role IN ('STAFF_COORDINATOR','JOINT_HEAD','COMMITTEE_MEMBER');
UPDATE messages SET sender_role='SYSTEM' WHERE sender_role IN ('STAFF_COORDINATOR','JOINT_HEAD','COMMITTEE_MEMBER');
UPDATE messages SET recipient_scope='EVENT_HEAD' WHERE recipient_scope='EVENT_LEAD';
UPDATE messages SET sender_role='EVENT_HEAD' WHERE sender_role='EVENT_LEAD';
UPDATE question_approval_history SET actor_role='EVENT_HEAD' WHERE actor_role='EVENT_LEAD';
UPDATE question_approval_history SET actor_role='SYSTEM' WHERE actor_role IN ('STAFF_COORDINATOR','JOINT_HEAD','COMMITTEE_MEMBER');
UPDATE audit_logs SET actor_role='EVENT_HEAD' WHERE actor_role='EVENT_LEAD';
UPDATE audit_logs SET actor_role=NULL WHERE actor_role IN ('STAFF_COORDINATOR','JOINT_HEAD','COMMITTEE_MEMBER','UNASSIGNED');
UPDATE audit_logs SET action='LEGACY_CHANGE', entity_type='HISTORY', details='Historical change'
 WHERE action LIKE '%COMMITTEE%' OR action LIKE '%COORDINATOR%' OR action='STAFF_APPROVED'
    OR UPPER(details) LIKE '%COORDINATOR%' OR UPPER(details) LIKE '%JOINT_HEAD%' OR UPPER(details) LIKE '%COMMITTEE%';
UPDATE audit_logs SET details=REPLACE(details,'EVENT_LEAD','EVENT_HEAD') WHERE details LIKE '%EVENT_LEAD%';

ALTER TABLE attempts ADD COLUMN retest_requested_at DATETIME(6) NULL;
ALTER TABLE attempts ADD COLUMN retest_requested_by BIGINT NULL;
ALTER TABLE attempts ADD COLUMN retest_reason VARCHAR(1000) NULL;
ALTER TABLE attempts ADD CONSTRAINT fk_retest_head FOREIGN KEY (retest_requested_by) REFERENCES users(id);
CREATE INDEX idx_event_retests ON attempts(test_id,status,id);
