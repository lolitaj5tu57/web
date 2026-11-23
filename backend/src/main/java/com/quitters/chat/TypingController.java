package com.quitters.chat;

import com.quitters.chat.dto.TypingEvent;
import com.quitters.chat.dto.TypingRequest;
import com.quitters.realtime.StompPrincipal;
import java.security.Principal;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

/**
 * Bonus: the typing indicator (docs/decisions.md section 8.4).
 * The browser sends {"chatId": 5} to /app/typing; the other user in that chat gets
 * {"chatId": 5, "userId": me, "typing": true} on /user/queue/typing.
 * Who is typing comes only from the socket's login (StompPrincipal), never from the message.
 * Not in the chat, or no longer connected: nothing is pushed and nothing is answered,
 * so the sender learns nothing about other chats.
 * When app.typing-indicator is false this controller does not exist, and /app/typing
 * frames are simply dropped.
 */
@Controller
@ConditionalOnBooleanProperty("app.typing-indicator")
public class TypingController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messaging;

    public TypingController(ChatService chatService, SimpMessagingTemplate messaging) {
        this.chatService = chatService;
        this.messaging = messaging;
    }

    @MessageMapping("/typing")
    void typing(TypingRequest request, Principal principal) {
        // the interceptor only lets logged-in sockets SEND, so this is always a StompPrincipal
        if (!(principal instanceof StompPrincipal user) || request.chatId() == null) {
            return;
        }
        long me = user.userId();
        boolean typing = request.typing() == null || request.typing();
        chatService.otherParticipant(me, request.chatId()).ifPresent(them ->
                messaging.convertAndSendToUser(Long.toString(them), "/queue/typing",
                        new TypingEvent(request.chatId(), me, typing)));
    }

    // a body that is not {"chatId": …}: ignore it, like any other frame we can't use
    @MessageExceptionHandler(MessageConversionException.class)
    void ignoreUnreadable() {
    }
}
