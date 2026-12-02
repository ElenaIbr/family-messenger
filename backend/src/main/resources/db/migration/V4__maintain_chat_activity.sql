CREATE FUNCTION update_chat_activity_from_message() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    UPDATE chats
    SET updated_at = NEW.created_at
    WHERE id = NEW.chat_id AND updated_at < NEW.created_at;
    RETURN NEW;
END;
$$;

CREATE TRIGGER messages_update_chat_activity
    AFTER INSERT ON messages
    FOR EACH ROW EXECUTE FUNCTION update_chat_activity_from_message();

-- Catch messages inserted since V3, when chat activity was last backfilled.
UPDATE chats AS chat
SET updated_at = latest.created_at
FROM (
    SELECT chat_id, MAX(created_at) AS created_at
    FROM messages
    GROUP BY chat_id
) AS latest
WHERE chat.id = latest.chat_id AND chat.updated_at < latest.created_at;
