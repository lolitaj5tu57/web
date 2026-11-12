package com.quitters.chat.dto;

import com.quitters.chat.MessageEntity;
import java.time.Instant;

/** A chat message. createdAt is UTC; the frontend shows it in local time. */
public record MessageResponse(
        long id,
        long chatId,
        long senderId,
        String content,
        Instant createdAt) {

    public static MessageResponse from(MessageEntity message) {
        return new MessageResponse(message.getId(), message.getChatId(),
                message.getSenderId(), message.getContent(), message.getCreatedAt());
    }
}
