ALTER TABLE chats ADD COLUMN message_revision BIGINT NOT NULL DEFAULT 0;

ALTER TABLE messages
    ADD COLUMN reply_to_message_id UUID,
    ADD COLUMN edited_at TIMESTAMPTZ,
    ADD COLUMN deleted_at TIMESTAMPTZ,
    ADD COLUMN revision BIGINT,
    ADD COLUMN original_content_hash BYTEA,
    ADD CONSTRAINT messages_no_self_reply CHECK (reply_to_message_id <> id),
    ADD CONSTRAINT fk_messages_reply_in_chat
        FOREIGN KEY (chat_id, reply_to_message_id) REFERENCES messages(chat_id, id);

WITH ranked AS (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY chat_id ORDER BY created_at, id) AS revision
    FROM messages
)
UPDATE messages AS message
SET revision = ranked.revision,
    original_content_hash = sha256(convert_to(message.content, 'UTF8'))
FROM ranked
WHERE message.id = ranked.id;

UPDATE chats AS chat
SET message_revision = latest.revision
FROM (SELECT chat_id, MAX(revision) AS revision FROM messages GROUP BY chat_id) AS latest
WHERE chat.id = latest.chat_id;

ALTER TABLE messages
    ALTER COLUMN revision SET NOT NULL,
    ALTER COLUMN original_content_hash SET NOT NULL,
    ADD CONSTRAINT messages_chat_revision_key UNIQUE (chat_id, revision);

CREATE INDEX idx_messages_reply_in_chat ON messages(chat_id, reply_to_message_id)
    WHERE reply_to_message_id IS NOT NULL;

CREATE FUNCTION assign_message_revision() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    -- The chat row lock lasts until commit, so a larger revision cannot become
    -- visible while a smaller revision in the same chat is still uncommitted.
    UPDATE chats SET message_revision = message_revision + 1
    WHERE id = NEW.chat_id RETURNING message_revision INTO NEW.revision;

    IF TG_OP = 'INSERT' THEN
        NEW.original_content_hash := sha256(convert_to(NEW.content, 'UTF8'));
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER messages_assign_revision
    BEFORE INSERT OR UPDATE OF content, edited_at, deleted_at ON messages
    FOR EACH ROW EXECUTE FUNCTION assign_message_revision();
