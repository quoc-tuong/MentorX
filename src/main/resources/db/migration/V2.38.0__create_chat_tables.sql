CREATE TABLE IF NOT EXISTS chat_rooms (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_type VARCHAR(30) NOT NULL,
    room_name VARCHAR(200),
    description VARCHAR(500),
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_private BOOLEAN NOT NULL DEFAULT TRUE,
    max_members INTEGER DEFAULT 2,
    member_count INTEGER NOT NULL DEFAULT 0,
    reference_id UUID,
    reference_type VARCHAR(50),
    last_activity_at TIMESTAMPTZ,
    last_message_id UUID,
    last_message_preview VARCHAR(200),
    last_message_at TIMESTAMPTZ,
    last_message_sender_id UUID,
    message_count BIGINT NOT NULL DEFAULT 0,
    room_settings JSONB,
    history_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    file_sharing_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    voice_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    video_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    avatar_url VARCHAR(500),
    archived_at TIMESTAMPTZ,
    archive_reason VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS room_type VARCHAR(30);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS room_name VARCHAR(200);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS description VARCHAR(500);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS created_by_user_id UUID;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS is_private BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS max_members INTEGER DEFAULT 2;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS member_count INTEGER DEFAULT 0;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS reference_id UUID;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS reference_type VARCHAR(50);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_activity_at TIMESTAMPTZ;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_message_id UUID;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_message_preview VARCHAR(200);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_message_at TIMESTAMPTZ;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_message_sender_id UUID;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS message_count BIGINT DEFAULT 0;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS room_settings JSONB;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS history_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS file_sharing_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS voice_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS video_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS avatar_url VARCHAR(500);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS archived_at TIMESTAMPTZ;
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS archive_reason VARCHAR(200);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ DEFAULT NOW();

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'chat_rooms' AND column_name = 'type'
    ) THEN
        UPDATE chat_rooms
        SET room_type = CASE LOWER(type::TEXT)
            WHEN 'direct' THEN 'DIRECT_MESSAGE'
            WHEN 'group' THEN 'PROJECT_GROUP'
            WHEN 'support' THEN 'SUPPORT_TICKET'
            ELSE COALESCE(room_type, 'DIRECT_MESSAGE')
        END
        WHERE room_type IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'chat_rooms' AND column_name = 'created_by'
    ) THEN
        UPDATE chat_rooms
        SET created_by_user_id = created_by
        WHERE created_by_user_id IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'chat_rooms' AND column_name = 'name'
    ) THEN
        UPDATE chat_rooms
        SET room_name = name
        WHERE room_name IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'chat_rooms' AND column_name = 'metadata'
    ) THEN
        UPDATE chat_rooms
        SET room_settings = metadata
        WHERE room_settings IS NULL;
    END IF;
END $$;

UPDATE chat_rooms SET room_type = 'DIRECT_MESSAGE' WHERE room_type IS NULL;
UPDATE chat_rooms SET is_active = TRUE WHERE is_active IS NULL;
UPDATE chat_rooms SET is_private = TRUE WHERE is_private IS NULL;
UPDATE chat_rooms SET max_members = 2 WHERE max_members IS NULL;
UPDATE chat_rooms SET member_count = 0 WHERE member_count IS NULL;
UPDATE chat_rooms SET message_count = 0 WHERE message_count IS NULL;
UPDATE chat_rooms SET history_enabled = TRUE WHERE history_enabled IS NULL;
UPDATE chat_rooms SET file_sharing_enabled = TRUE WHERE file_sharing_enabled IS NULL;
UPDATE chat_rooms SET voice_enabled = TRUE WHERE voice_enabled IS NULL;
UPDATE chat_rooms SET video_enabled = TRUE WHERE video_enabled IS NULL;
UPDATE chat_rooms SET created_at = NOW() WHERE created_at IS NULL;
UPDATE chat_rooms SET updated_at = NOW() WHERE updated_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_chat_room_type ON chat_rooms(room_type);
CREATE INDEX IF NOT EXISTS idx_chat_room_created_by ON chat_rooms(created_by_user_id);
CREATE INDEX IF NOT EXISTS idx_chat_room_active ON chat_rooms(is_active);
CREATE INDEX IF NOT EXISTS idx_chat_room_last_activity ON chat_rooms(last_activity_at DESC);
CREATE INDEX IF NOT EXISTS idx_chat_room_reference ON chat_rooms(reference_type, reference_id);

CREATE TABLE IF NOT EXISTS chat_room_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    chat_room_id UUID NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    member_role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    left_at TIMESTAMPTZ,
    last_seen_at TIMESTAMPTZ,
    last_read_message_id UUID,
    last_read_at TIMESTAMPTZ,
    unread_count INTEGER NOT NULL DEFAULT 0,
    is_muted BOOLEAN NOT NULL DEFAULT FALSE,
    muted_at TIMESTAMPTZ,
    muted_until TIMESTAMPTZ,
    is_typing BOOLEAN NOT NULL DEFAULT FALSE,
    typing_started_at TIMESTAMPTZ,
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    nickname VARCHAR(100),
    status_message VARCHAR(200),
    can_send_messages BOOLEAN NOT NULL DEFAULT TRUE,
    can_share_files BOOLEAN NOT NULL DEFAULT TRUE,
    can_invite_members BOOLEAN NOT NULL DEFAULT FALSE,
    invited_by_user_id UUID REFERENCES users(id),
    leave_reason VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_chat_room_members_room_user UNIQUE (chat_room_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_chat_member_room_id ON chat_room_members(chat_room_id);
CREATE INDEX IF NOT EXISTS idx_chat_member_user_id ON chat_room_members(user_id);
CREATE INDEX IF NOT EXISTS idx_chat_member_active ON chat_room_members(is_active);
CREATE INDEX IF NOT EXISTS idx_chat_member_role ON chat_room_members(member_role);
CREATE INDEX IF NOT EXISTS idx_chat_member_joined ON chat_room_members(joined_at DESC);

DO $$
BEGIN
    IF to_regclass('public.chat_room_participants') IS NOT NULL THEN
        EXECUTE '
            INSERT INTO chat_room_members (
                chat_room_id,
                user_id,
                member_role,
                is_active,
                joined_at,
                left_at,
                last_read_at,
                is_muted,
                created_at,
                updated_at
            )
            SELECT
                room_id,
                user_id,
                CASE WHEN COALESCE(is_admin, FALSE) THEN ''ADMIN'' ELSE ''MEMBER'' END,
                left_at IS NULL,
                COALESCE(joined_at, NOW()),
                left_at,
                last_read_at,
                COALESCE(is_muted, FALSE),
                COALESCE(joined_at, NOW()),
                NOW()
            FROM chat_room_participants
            ON CONFLICT (chat_room_id, user_id) DO NOTHING
        ';
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    chat_room_id UUID NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES users(id),
    message_type VARCHAR(30) NOT NULL,
    content TEXT,
    sent_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reply_to_message_id UUID REFERENCES messages(id),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMPTZ,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,
    deleted_by_user_id UUID REFERENCES users(id),
    attachment_url VARCHAR(500),
    attachment_filename VARCHAR(255),
    attachment_mime_type VARCHAR(100),
    attachment_size BIGINT,
    thumbnail_url VARCHAR(500),
    duration_seconds INTEGER,
    metadata JSONB,
    read_count INTEGER NOT NULL DEFAULT 0,
    reaction_count INTEGER NOT NULL DEFAULT 0,
    is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    pinned_at TIMESTAMPTZ,
    pinned_by_user_id UUID REFERENCES users(id),
    is_system_message BOOLEAN NOT NULL DEFAULT FALSE,
    priority_level INTEGER DEFAULT 0,
    language VARCHAR(10),
    needs_translation BOOLEAN NOT NULL DEFAULT FALSE,
    client_message_id VARCHAR(100),
    device_type VARCHAR(20),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE messages ADD COLUMN IF NOT EXISTS chat_room_id UUID;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS sender_id UUID;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS message_type VARCHAR(30);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS content TEXT;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS sent_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE messages ADD COLUMN IF NOT EXISTS reply_to_message_id UUID;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS is_edited BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS edited_at TIMESTAMPTZ;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS deleted_by_user_id UUID;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS attachment_url VARCHAR(500);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS attachment_filename VARCHAR(255);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS attachment_mime_type VARCHAR(100);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS attachment_size BIGINT;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS thumbnail_url VARCHAR(500);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS duration_seconds INTEGER;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS metadata JSONB;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS read_count INTEGER DEFAULT 0;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS reaction_count INTEGER DEFAULT 0;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS is_pinned BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS pinned_at TIMESTAMPTZ;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS pinned_by_user_id UUID;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS is_system_message BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS priority_level INTEGER DEFAULT 0;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS language VARCHAR(10);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS needs_translation BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS client_message_id VARCHAR(100);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS device_type VARCHAR(20);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE messages ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ DEFAULT NOW();

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'messages' AND column_name = 'room_id'
    ) THEN
        UPDATE messages
        SET chat_room_id = room_id
        WHERE chat_room_id IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'messages' AND column_name = 'type'
    ) THEN
        UPDATE messages
        SET message_type = CASE UPPER(type::TEXT)
            WHEN 'TEXT' THEN 'TEXT'
            WHEN 'IMAGE' THEN 'IMAGE'
            WHEN 'FILE' THEN 'FILE'
            WHEN 'SYSTEM' THEN 'SYSTEM'
            ELSE COALESCE(message_type, 'TEXT')
        END
        WHERE message_type IS NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'messages' AND column_name = 'reply_to_id'
    ) THEN
        UPDATE messages
        SET reply_to_message_id = reply_to_id
        WHERE reply_to_message_id IS NULL;
    END IF;
END $$;

UPDATE messages SET message_type = 'TEXT' WHERE message_type IS NULL;
UPDATE messages SET sent_at = NOW() WHERE sent_at IS NULL;
UPDATE messages SET is_edited = FALSE WHERE is_edited IS NULL;
UPDATE messages SET is_deleted = FALSE WHERE is_deleted IS NULL;
UPDATE messages SET read_count = 0 WHERE read_count IS NULL;
UPDATE messages SET reaction_count = 0 WHERE reaction_count IS NULL;
UPDATE messages SET is_pinned = FALSE WHERE is_pinned IS NULL;
UPDATE messages SET is_system_message = FALSE WHERE is_system_message IS NULL;
UPDATE messages SET priority_level = 0 WHERE priority_level IS NULL;
UPDATE messages SET needs_translation = FALSE WHERE needs_translation IS NULL;
UPDATE messages SET created_at = NOW() WHERE created_at IS NULL;
UPDATE messages SET updated_at = NOW() WHERE updated_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_message_chat_room_id ON messages(chat_room_id);
CREATE INDEX IF NOT EXISTS idx_message_sender_id ON messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_message_type ON messages(message_type);
CREATE INDEX IF NOT EXISTS idx_message_sent_at ON messages(sent_at DESC);
CREATE INDEX IF NOT EXISTS idx_message_room_sent ON messages(chat_room_id, sent_at DESC);
CREATE INDEX IF NOT EXISTS idx_message_reply_to ON messages(reply_to_message_id);
CREATE INDEX IF NOT EXISTS idx_message_edited ON messages(is_edited);
CREATE INDEX IF NOT EXISTS idx_message_deleted ON messages(is_deleted);

CREATE TABLE IF NOT EXISTS user_blocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_user_id UUID NOT NULL REFERENCES users(id),
    blocked_user_id UUID NOT NULL REFERENCES users(id),
    blocked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    block_reason VARCHAR(500),
    block_type VARCHAR(20) DEFAULT 'ALL',
    unblocked_at TIMESTAMPTZ,
    unblock_reason VARCHAR(200),
    is_reported BOOLEAN NOT NULL DEFAULT FALSE,
    reported_at TIMESTAMPTZ,
    report_id UUID,
    is_mutual BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ,
    is_temporary BOOLEAN NOT NULL DEFAULT FALSE,
    block_count INTEGER NOT NULL DEFAULT 1,
    last_interaction_at TIMESTAMPTZ,
    last_interaction_type VARCHAR(50),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_user_blocks_blocker_blocked UNIQUE (blocker_user_id, blocked_user_id)
);

CREATE INDEX IF NOT EXISTS idx_user_block_blocker ON user_blocks(blocker_user_id);
CREATE INDEX IF NOT EXISTS idx_user_block_blocked ON user_blocks(blocked_user_id);
CREATE INDEX IF NOT EXISTS idx_user_block_active ON user_blocks(is_active);
CREATE INDEX IF NOT EXISTS idx_user_block_created ON user_blocks(blocked_at DESC);
