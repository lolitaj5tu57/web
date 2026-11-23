package com.quitters.chat.dto;

/** Pushed to the other user on /user/queue/typing: who is (or stopped) typing in which chat. */
public record TypingEvent(long chatId, long userId, boolean typing) {
}
