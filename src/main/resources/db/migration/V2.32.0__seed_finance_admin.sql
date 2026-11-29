-- Insert a Finance Admin for testing withdrawal maker-checker flow
INSERT INTO users (
    id, email, password_hash, full_name, display_name, status, is_email_verified
) VALUES (
    'f1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d', 
    'finance@mentorx.demo', 
    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', -- password
    'Finance Admin', 
    'Finance', 
    'ACTIVE', 
    true
) ON CONFLICT (email) DO NOTHING;

INSERT INTO user_roles (user_id, role_name) 
VALUES ('f1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d', 'ADMIN')
ON CONFLICT (user_id, role_name) DO NOTHING;
