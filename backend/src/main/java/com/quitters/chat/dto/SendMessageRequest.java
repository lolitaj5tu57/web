package com.quitters.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /chats/{chatId}/messages body: {"content": "..."}, 1 to 1000 characters. */
public record SendMessageRequest(@NotBlank @Size(max = 1000) String content) {
}
