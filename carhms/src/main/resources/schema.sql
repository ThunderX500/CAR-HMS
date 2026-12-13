CREATE TABLE IF NOT EXISTS walky_write_lock (id INTEGER PRIMARY KEY);
INSERT INTO walky_write_lock (id) SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM walky_write_lock WHERE id = 1);
CREATE TABLE IF NOT EXISTS hikers (
 id VARCHAR(100) PRIMARY KEY, email VARCHAR(320) NOT NULL UNIQUE, first_name VARCHAR(200) NOT NULL,
 last_name VARCHAR(200) NOT NULL, phone VARCHAR(50) NOT NULL, home_address TEXT NOT NULL,
 birth_date VARCHAR(40) NOT NULL, emergency_name VARCHAR(200) NOT NULL, emergency_phone VARCHAR(50) NOT NULL,
 skill VARCHAR(40) NOT NULL, waiver_date VARCHAR(40) NOT NULL, guardian VARCHAR(200)
);
CREATE TABLE IF NOT EXISTS membership_history (
 hiker_id VARCHAR(100) NOT NULL REFERENCES hikers(id), seq INTEGER NOT NULL,
 from_status VARCHAR(40) NOT NULL, to_status VARCHAR(40) NOT NULL, actor VARCHAR(320) NOT NULL,
 occurred_at VARCHAR(50) NOT NULL, PRIMARY KEY(hiker_id,seq)
);
CREATE TABLE IF NOT EXISTS certifications (
 hiker_id VARCHAR(100) PRIMARY KEY REFERENCES hikers(id), certificate_number VARCHAR(200) NOT NULL,
 issued_on VARCHAR(40) NOT NULL, expires_on VARCHAR(40) NOT NULL, organizer_level VARCHAR(40) NOT NULL,
 actor VARCHAR(320) NOT NULL, occurred_at VARCHAR(50) NOT NULL
);
CREATE TABLE IF NOT EXISTS invitations (
 id VARCHAR(100) PRIMARY KEY, code_hash VARCHAR(64) NOT NULL UNIQUE, email VARCHAR(320) NOT NULL, used BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS hikes (
 id VARCHAR(100) PRIMARY KEY, organizer_id VARCHAR(100) NOT NULL, organizer_email VARCHAR(320) NOT NULL,
 organizer_name VARCHAR(400) NOT NULL, title VARCHAR(120) NOT NULL, description TEXT NOT NULL,
 trail_name VARCHAR(200) NOT NULL, difficulty VARCHAR(40) NOT NULL, trailhead TEXT NOT NULL,
 latitude DOUBLE PRECISION NOT NULL, longitude DOUBLE PRECISION NOT NULL,
 hike_date VARCHAR(40) NOT NULL, start_time VARCHAR(40) NOT NULL, duration_iso VARCHAR(50) NOT NULL,
 deadline VARCHAR(40) NOT NULL, capacity INTEGER NOT NULL CHECK(capacity>0), status VARCHAR(40) NOT NULL,
 cancel_reason TEXT, cancel_actor_kind VARCHAR(40), cancel_actor_id VARCHAR(320), cancelled_at VARCHAR(50)
);
CREATE TABLE IF NOT EXISTS hike_status_history (
 hike_id VARCHAR(100) NOT NULL REFERENCES hikes(id), seq INTEGER NOT NULL,
 from_status VARCHAR(40), to_status VARCHAR(40) NOT NULL, actor_kind VARCHAR(40) NOT NULL,
 actor_id VARCHAR(320) NOT NULL, occurred_at VARCHAR(50) NOT NULL, PRIMARY KEY(hike_id,seq)
);
CREATE TABLE IF NOT EXISTS signups (
 id VARCHAR(100) PRIMARY KEY, hike_id VARCHAR(100) NOT NULL REFERENCES hikes(id), seq INTEGER NOT NULL,
 hiker_id VARCHAR(100) NOT NULL, hiker_email VARCHAR(320) NOT NULL, hiker_name VARCHAR(400) NOT NULL,
 requested_at VARCHAR(50) NOT NULL, status VARCHAR(40) NOT NULL, UNIQUE(hike_id,seq)
);
CREATE INDEX IF NOT EXISTS signups_by_hiker ON signups(hiker_id);
CREATE INDEX IF NOT EXISTS hikes_by_status ON hikes(status);
CREATE TABLE IF NOT EXISTS domain_events (
 id VARCHAR(100) PRIMARY KEY, aggregate_id VARCHAR(100) NOT NULL, operation VARCHAR(100) NOT NULL,
 occurred_at VARCHAR(50) NOT NULL, subject_id VARCHAR(100) NOT NULL, previous_state VARCHAR(100), new_state VARCHAR(100)
);
CREATE TABLE IF NOT EXISTS accounts (
 email VARCHAR(320) PRIMARY KEY, password_hash VARCHAR(100) NOT NULL,
 account_role VARCHAR(20) NOT NULL CHECK(account_role IN ('ADMIN','HIKER'))
);

CREATE TABLE IF NOT EXISTS notification_outbox (
 id VARCHAR(100) PRIMARY KEY, recipient VARCHAR(320) NOT NULL, kind VARCHAR(40) NOT NULL,
 body TEXT NOT NULL, sent BOOLEAN NOT NULL DEFAULT FALSE, attempts INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS reminder_sent (
 hike_id VARCHAR(100) NOT NULL REFERENCES hikes(id), reminder_date VARCHAR(40) NOT NULL,
 PRIMARY KEY(hike_id,reminder_date)
);

ALTER TABLE hikes ADD COLUMN IF NOT EXISTS meeting_latitude DOUBLE PRECISION;
ALTER TABLE hikes ADD COLUMN IF NOT EXISTS meeting_longitude DOUBLE PRECISION;
CREATE TABLE IF NOT EXISTS catalogue_cache (
 id INTEGER PRIMARY KEY, payload TEXT NOT NULL, retrieved_on VARCHAR(40) NOT NULL
);
