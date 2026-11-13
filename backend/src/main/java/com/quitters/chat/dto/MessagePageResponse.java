package com.quitters.chat.dto;

import java.util.List;

/**
 * GET /chats/{chatId}/messages response: newest first.
 * hasMore = there are older messages; load them with ?before=(id of the last one here).
 */
public record MessagePageResponse(List<MessageResponse> messages, boolean hasMore) {
}
