INSERT INTO users (login, password_hash, password_salt)
VALUES ('demo', 'demo_hash', 'demo_salt')
ON CONFLICT (login) DO NOTHING;

INSERT INTO profiles (user_id, name, is_online)
SELECT id, 'Demo User', TRUE
FROM users
WHERE login = 'demo'
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO chats (title, is_group, last_message)
SELECT 'Общий', TRUE, 'Добро пожаловать!'
WHERE NOT EXISTS (SELECT 1 FROM chats WHERE title = 'Общий');

INSERT INTO chats (title, is_group, last_message)
SELECT 'Учеба', TRUE, 'Чат проекта'
WHERE NOT EXISTS (SELECT 1 FROM chats WHERE title = 'Учеба');