package com.quitters.chat.dto;

/** GET /chats/unread response: unread messages over all my chats (the navbar icon). */
public record UnreadResponse(long total) {
}
