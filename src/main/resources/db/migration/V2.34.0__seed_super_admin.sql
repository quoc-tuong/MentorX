-- Insert the SUPER_ADMIN role if it does not exist
INSERT INTO roles (id, role_name, description, created_at)
VALUES (
    gen_random_uuid(),
    'SUPER_ADMIN',
    'Root administrator with ultimate control. Cannot be modified or deleted by other admins.',
    CURRENT_TIMESTAMP
)
ON CONFLICT (role_name) DO NOTHING;

-- Insert a default Super Admin user for testing
INSERT INTO users (
    id, email, password_hash, full_name, display_name, status, is_email_verified, created_at, updated_at
) VALUES (
    'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f', 
    'nguyendinhthanh.it@gmail.com', 
    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', -- password
    'System Super Admin', 
    'Root', 
    'ACTIVE', 
    true,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
) ON CONFLICT (email) DO NOTHING;

-- Assign the SUPER_ADMIN role to the superadmin user
INSERT INTO user_roles (user_id, role_id, granted_at) 
SELECT 
    'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f', 
    r.id,
    CURRENT_TIMESTAMP
FROM roles r 
WHERE r.role_name = 'SUPER_ADMIN'
ON CONFLICT (user_id, role_id) DO NOTHING;
