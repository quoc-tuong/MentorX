-- Seed default system roles if they do not exist
INSERT INTO roles (id, role_name, description, created_at)
VALUES 
    (gen_random_uuid(), 'ADMIN', 'Full system access and control', CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'MODERATOR', 'Content moderation and user management', CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'USER', 'Standard platform user', CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'MENTOR', 'Approved mentor with course and job posting rights', CURRENT_TIMESTAMP)
ON CONFLICT (role_name) DO NOTHING;
