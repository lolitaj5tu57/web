package com.quitters.chat.dto;

/**
 * What the browser sends to /app/typing: {"chatId": 5} while typing (at most every 2 s),
 * and {"chatId": 5, "typing": false} when the input is cleared or the message is sent.
 * typing is optional and means true when left out.
 */
public record TypingRequest(Long chatId, Boolean typing) {
}
