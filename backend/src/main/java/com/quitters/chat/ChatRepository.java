package com.quitters.chat;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRepository extends JpaRepository<ChatEntity, Long> {
    Optional<ChatEntity> findByUserAIdAndUserBId(Long userAId, Long userBId);

    @Query("""
            SELECT chat
            FROM ChatEntity chat
            WHERE chat.id = :chatId
              AND (chat.userAId = :userId OR chat.userBId = :userId)
            """)
    Optional<ChatEntity> findByIdForParticipant(
            @Param("chatId") Long chatId,
            @Param("userId") Long userId);

    @Query(value = """
            SELECT chat.id AS "chatId",
                   CASE WHEN chat.user_a_id = :userId
                        THEN chat.user_b_id ELSE chat.user_a_id END AS "otherUserId",
                   chat.last_message_at AS "lastMessageAt",
                   latest.content AS "preview",
                   COALESCE(unread.unread_count, 0) AS "unreadCount"
            FROM chats chat
            LEFT JOIN LATERAL (
                SELECT message.content
                FROM messages message
                WHERE message.chat_id = chat.id
                ORDER BY message.created_at DESC, message.id DESC
                LIMIT 1
            ) latest ON TRUE
            LEFT JOIN LATERAL (
                SELECT COUNT(*) AS unread_count
                FROM messages message
                WHERE message.chat_id = chat.id
                  AND message.sender_id <> :userId
                  AND message.read_at IS NULL
            ) unread ON TRUE
            WHERE chat.user_a_id = :userId OR chat.user_b_id = :userId
            ORDER BY chat.last_message_at DESC NULLS LAST
            """, nativeQuery = true)
    List<ChatSummaryProjection> findSummariesForUser(@Param("userId") Long userId);
}
