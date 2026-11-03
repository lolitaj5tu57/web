package com.quitters.chat;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    @Query(value = """
            SELECT *
            FROM messages
            WHERE chat_id = :chatId
            ORDER BY created_at DESC, id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<MessageEntity> findLatestMessages(
            @Param("chatId") Long chatId,
            @Param("limit") int limit
    );

    @Query(value = """
            SELECT *
            FROM messages
            WHERE chat_id = :chatId
              AND (created_at, id) < (:createdAt, :messageId)
            ORDER BY created_at DESC, id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<MessageEntity> findOlderMessages(
            @Param("chatId") Long chatId,
            @Param("createdAt") Instant createdAt,
            @Param("messageId") Long messageId,
            @Param("limit") int limit
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE messages AS message
            SET read_at = CURRENT_TIMESTAMP
            FROM chats AS chat
            WHERE message.chat_id = chat.id
              AND chat.id = :chatId
              AND (chat.user_a_id = :userId OR chat.user_b_id = :userId)
              AND message.sender_id <> :userId
              AND message.read_at IS NULL
            """, nativeQuery = true)
    int markIncomingMessagesRead(
            @Param("chatId") Long chatId,
            @Param("userId") Long userId);

    @Query(value = """
            SELECT COUNT(*)
            FROM messages AS message
            JOIN chats AS chat ON chat.id = message.chat_id
            WHERE (chat.user_a_id = :userId OR chat.user_b_id = :userId)
              AND message.sender_id <> :userId
              AND message.read_at IS NULL
            """, nativeQuery = true)
    long countUnreadForUser(@Param("userId") Long userId);
}
