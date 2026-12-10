SET search_path TO "iam";

INSERT INTO account (id, username, display_name, password_hash, status, kind, created_at, updated_at, created_by, updated_by)
VALUES (101, 'system',    'System',    NULL,                                                           'BLOCKED', 'BOT',  '2026-06-06 00:00:00 +00:00', '2026-06-06 00:00:00 +00:00', 'bot:101', 'bot:101')
     , (201, 'admin',     'Admin',     '$2y$05$S3HiQDVpBe2fm8aQWSeWheY2k9jbVSOeW8GXOV5o0088UW6tLHO0y', 'ACTIVE',  'USER', '2026-06-06 00:00:00 +00:00', '2026-06-06 00:00:00 +00:00', 'bot:101', 'bot:101')
     , (401, 'anonymous', 'Anonymous', NULL,                                                           'ACTIVE',  'USER', '2026-06-06 00:00:00 +00:00', '2026-06-06 00:00:00 +00:00', 'bot:101', 'bot:101')
;

INSERT INTO account_permission (id, account_id, code, created_at, updated_at, created_by, updated_by)
VALUES (2001, 201, 'libci:any:admin', '2026-06-06 00:00:00 +00:00', '2026-06-06 00:00:00 +00:00', 'bot:101', 'bot:101')
;
