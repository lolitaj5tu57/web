package com.quitters.chat.dto;

/** POST /chats/with/{userId} response: the chat to open. */
public record OpenChatResponse(long chatId) {
}
