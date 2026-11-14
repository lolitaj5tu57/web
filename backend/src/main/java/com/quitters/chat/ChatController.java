package com.quitters.chat;

import com.quitters.chat.dto.ChatSummaryResponse;
import com.quitters.chat.dto.MessagePageResponse;
import com.quitters.chat.dto.MessageResponse;
import com.quitters.chat.dto.OpenChatResponse;
import com.quitters.chat.dto.SendMessageRequest;
import com.quitters.chat.dto.UnreadResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chat REST API (docs/decisions.md section 9). Every chat route answers 404 unless
 * I am in the chat and still connected to the other user.
 *
 * POST /chats/with/{userId}                     start or resume  -> {chatId}
 * GET  /chats                                   my chats         -> [{chatId, otherUserId,
 *                                                                   lastMessageAt, preview,
 *                                                                   unreadCount}]
 * GET  /chats/unread                            navbar icon      -> {total}
 * GET  /chats/{chatId}/messages?before=&limit=  history          -> {messages, hasMore}
 * POST /chats/{chatId}/messages                 send {content}   -> 201 message
 * POST /chats/{chatId}/read                     mark as read     -> 204
 */
@RestController
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    // JwtFilter stores the user id (a Long) as the principal
    @PostMapping("/chats/with/{userId}")
    OpenChatResponse openChat(@AuthenticationPrincipal Long me, @PathVariable long userId) {
        return new OpenChatResponse(chatService.openChat(me, userId));
    }

    @GetMapping("/chats")
    List<ChatSummaryResponse> chatList(@AuthenticationPrincipal Long me) {
        return chatService.chatList(me);
    }

    @GetMapping("/chats/unread")
    UnreadResponse unread(@AuthenticationPrincipal Long me) {
        return new UnreadResponse(chatService.unreadTotal(me));
    }

    @GetMapping("/chats/{chatId}/messages")
    MessagePageResponse history(@AuthenticationPrincipal Long me,
                                @PathVariable long chatId,
                                @RequestParam(required = false) Long before,
                                @RequestParam(required = false) Integer limit) {
        return chatService.history(me, chatId, before, limit);
    }

    @PostMapping("/chats/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    MessageResponse send(@AuthenticationPrincipal Long me,
                         @PathVariable long chatId,
                         @Valid @RequestBody SendMessageRequest request) {
        return chatService.send(me, chatId, request.content());
    }

    @PostMapping("/chats/{chatId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@AuthenticationPrincipal Long me, @PathVariable long chatId) {
        chatService.markRead(me, chatId);
    }
}
