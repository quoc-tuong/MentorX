-- Fix: V2.34.0 used a hardcoded UUID for the SUPER_ADMIN role assignment.
-- If the email already existed (with a different UUID), the role was assigned
-- to a non-existent user, leaving the real user without SUPER_ADMIN privileges.

-- Step 1: Remove orphaned role assignment pointing to the hardcoded UUID
-- (only if that UUID does not correspond to an actual active user)
DELETE FROM user_roles
WHERE user_id = 'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f'
  AND NOT EXISTS (
      SELECT 1 FROM users
      WHERE id = 'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f'
        AND deleted_at IS NULL
  );

-- Step 2: Remove the ghost user row if it was inserted by V2.34.0
-- but is not the real account (i.e. there is another user with the same email)
DELETE FROM users
WHERE id = 'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f'
  AND EXISTS (
      SELECT 1 FROM users u2
      WHERE u2.email = 'nguyendinhthanh.it@gmail.com'
        AND u2.id <> 'f9e8d7c6-b5a4-4c3d-2e1f-0a9b8c7d6e5f'
        AND u2.deleted_at IS NULL
  );

-- Step 3: Assign SUPER_ADMIN to the real user (looked up by email, not UUID)
INSERT INTO user_roles (user_id, role_id, granted_at)
SELECT u.id, r.id, CURRENT_TIMESTAMP
FROM users u
CROSS JOIN roles r
WHERE u.email = 'nguyendinhthanh.it@gmail.com'
  AND u.deleted_at IS NULL
  AND r.role_name = 'SUPER_ADMIN'
ON CONFLICT (user_id, role_id) DO NOTHING;
