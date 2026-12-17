ALTER TABLE chats
    ADD COLUMN last_message_at TIMESTAMPTZ;

UPDATE chats c
SET last_message_at = (SELECT MAX(m.sent_at) FROM messages m WHERE m.chat_id = c.id);

ALTER TABLE chat_members
    ADD COLUMN hidden BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN pinned BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN pinned_at TIMESTAMPTZ;
