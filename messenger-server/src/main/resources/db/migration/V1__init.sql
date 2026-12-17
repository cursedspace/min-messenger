CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login VARCHAR(20) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL,
    password_salt VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE profiles (
    user_id BIGINT PRIMARY KEY REFERENCES users (id),
    name VARCHAR(20) NOT NULL,
    phone VARCHAR(20),
    description VARCHAR(150),
    birth_date DATE,
    avatar_path VARCHAR(300),
    last_active TIMESTAMPTZ,
    is_online BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE chats (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title VARCHAR(80),
    is_group BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_message VARCHAR(20),
    avatar_path VARCHAR(300)
);

CREATE TABLE chat_members (
    chat_id BIGINT NOT NULL REFERENCES chats (id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    PRIMARY KEY (chat_id, user_id)
);

CREATE TABLE messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    chat_id BIGINT NOT NULL REFERENCES chats (id),
    sender_id BIGINT NOT NULL REFERENCES users (id),
    sender_name VARCHAR(20) NOT NULL,
    text VARCHAR(1000) NOT NULL,
    sent_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_messages_chat_sent ON messages (chat_id, sent_at);
