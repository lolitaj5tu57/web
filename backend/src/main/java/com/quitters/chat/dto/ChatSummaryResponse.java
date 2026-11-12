package com.quitters.chat.dto;

import java.time.Instant;

/**
 * One row of GET /chats. lastMessageAt and preview are null while the chat has no messages.
 * unreadCount counts messages the other user sent that I have not read yet.
 */
public record ChatSummaryResponse(
        long chatId,
        long otherUserId,
        Instant lastMessageAt,
        String preview,
        long unreadCount) {
}
