
package com.elenaibraeva.familymessenger.backend.chat

import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class ChatMemberRepository(private val jdbcTemplate: JdbcTemplate) {
    fun isMember(chatId: UUID, userId: UUID): Boolean {
        val count = jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*)
            FROM chat_members
            WHERE chat_id = ? AND user_id = ?
            """.trimIndent(),
            Int::class.java,
            chatId,
            userId
        )

        return count == 1
    }

    fun lockMembership(chatId: UUID, userId: UUID): Boolean =
        jdbcTemplate.queryForList(
            "SELECT user_id FROM chat_members WHERE chat_id = ? AND user_id = ? FOR NO KEY UPDATE",
            UUID::class.java, chatId, userId,
        ).isNotEmpty()

    // The caller holds the membership lock. A separate statement sees any previously committed marker.
    fun advanceReadMarker(chatId: UUID, userId: UUID, messageId: UUID): UUID? =
        jdbcTemplate.queryForList(
            """
            WITH target AS (
                SELECT id, chat_id, created_at FROM messages WHERE chat_id = ? AND id = ?
            ), advanced AS (
                UPDATE chat_members AS member
                SET last_read_message_id = target.id
                FROM target
                WHERE member.chat_id = target.chat_id AND member.user_id = ?
                  AND (member.last_read_message_id IS NULL OR EXISTS (
                      SELECT 1 FROM messages AS prior
                      WHERE prior.chat_id = member.chat_id AND prior.id = member.last_read_message_id
                        AND (prior.created_at, prior.id) < (target.created_at, target.id)
                  ))
                RETURNING member.last_read_message_id
            )
            SELECT COALESCE(advanced.last_read_message_id, member.last_read_message_id)
            FROM target
            JOIN chat_members AS member ON member.chat_id = target.chat_id AND member.user_id = ?
            LEFT JOIN advanced ON TRUE
            """.trimIndent(),
            UUID::class.java, chatId, messageId, userId, userId,
        ).singleOrNull()
}
