ALTER TABLE chats
    ADD COLUMN updated_at TIMESTAMPTZ,
    ADD COLUMN direct_user_low_id UUID,
    ADD COLUMN direct_user_high_id UUID;

UPDATE chats AS chat
SET updated_at = GREATEST(chat.created_at, (
    SELECT MAX(created_at) FROM messages WHERE chat_id = chat.id
));

ALTER TABLE chats
    ALTER COLUMN updated_at SET DEFAULT NOW(),
    ALTER COLUMN updated_at SET NOT NULL;

-- Ambiguous legacy conversations require explicit reconciliation before migration.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM chats AS chat
        LEFT JOIN chat_members AS member ON member.chat_id = chat.id
        WHERE chat.type = 'DIRECT'
        GROUP BY chat.id
        HAVING COUNT(member.user_id) <> 2
    ) THEN
        RAISE EXCEPTION 'Each existing DIRECT chat must have exactly two members';
    END IF;
END;
$$;

WITH pairs AS (
    SELECT chat_id, ARRAY_AGG(user_id ORDER BY user_id) AS users
    FROM chat_members
    GROUP BY chat_id
)
UPDATE chats AS chat
SET direct_user_low_id = pairs.users[1],
    direct_user_high_id = pairs.users[2]
FROM pairs
WHERE chat.id = pairs.chat_id AND chat.type = 'DIRECT';

ALTER TABLE chats
    ADD CONSTRAINT chats_direct_pair_check CHECK (
        (type = 'DIRECT' AND direct_user_low_id IS NOT NULL
            AND direct_user_high_id IS NOT NULL AND direct_user_low_id < direct_user_high_id)
        OR (type = 'GROUP' AND direct_user_low_id IS NULL AND direct_user_high_id IS NULL)
    ),
    ADD CONSTRAINT chats_direct_pair_key UNIQUE (direct_user_low_id, direct_user_high_id),
    ADD CONSTRAINT fk_chats_direct_low_member
        FOREIGN KEY (id, direct_user_low_id) REFERENCES chat_members(chat_id, user_id)
        DEFERRABLE INITIALLY DEFERRED,
    ADD CONSTRAINT fk_chats_direct_high_member
        FOREIGN KEY (id, direct_user_high_id) REFERENCES chat_members(chat_id, user_id)
        DEFERRABLE INITIALLY DEFERRED;

-- The pair defines the conversation identity and cannot change once created.
CREATE FUNCTION enforce_chat_identity() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF ROW(NEW.type, NEW.direct_user_low_id, NEW.direct_user_high_id)
        IS DISTINCT FROM ROW(OLD.type, OLD.direct_user_low_id, OLD.direct_user_high_id) THEN
        RAISE EXCEPTION 'Chat type and direct participants are immutable'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER chats_identity_check
    BEFORE UPDATE OF type, direct_user_low_id, direct_user_high_id ON chats
    FOR EACH ROW EXECUTE FUNCTION enforce_chat_identity();

CREATE FUNCTION enforce_direct_chat_membership() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    chat chats%ROWTYPE;
BEGIN
    SELECT * INTO chat FROM chats WHERE id = NEW.chat_id FOR KEY SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Chat must exist before adding members' USING ERRCODE = '23503';
    END IF;
    IF chat.type = 'DIRECT'
        AND NEW.user_id NOT IN (chat.direct_user_low_id, chat.direct_user_high_id) THEN
        RAISE EXCEPTION 'User is outside the direct chat pair'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER chat_members_direct_pair_check
    BEFORE INSERT OR UPDATE OF chat_id, user_id ON chat_members
    FOR EACH ROW EXECUTE FUNCTION enforce_direct_chat_membership();

ALTER TABLE messages ADD COLUMN client_message_id UUID;
UPDATE messages SET client_message_id = id;
ALTER TABLE messages
    ALTER COLUMN client_message_id SET NOT NULL,
    ADD CONSTRAINT messages_client_message_key UNIQUE (chat_id, sender_id, client_message_id),
    ADD CONSTRAINT messages_chat_id_id_key UNIQUE (chat_id, id),
    ADD CONSTRAINT fk_messages_sender_membership
        FOREIGN KEY (chat_id, sender_id) REFERENCES chat_members(chat_id, user_id);

ALTER TABLE chat_members
    ADD COLUMN last_read_message_id UUID,
    ADD CONSTRAINT fk_chat_members_last_read_message
        FOREIGN KEY (chat_id, last_read_message_id) REFERENCES messages(chat_id, id);
