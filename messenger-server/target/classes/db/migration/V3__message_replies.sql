ALTER TABLE messages
    ADD COLUMN reply_to_id BIGINT REFERENCES messages (id) ON DELETE SET NULL,
    ADD COLUMN reply_to_author VARCHAR(20),
    ADD COLUMN reply_to_text VARCHAR(1000);
