package com.quitters.chat;

import java.time.Instant;

public interface ChatSummaryProjection {
    Long getChatId();

    Long getOtherUserId();

    Instant getLastMessageAt();

    String getPreview();

    long getUnreadCount();
}
