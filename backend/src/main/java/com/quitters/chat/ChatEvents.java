package com.quitters.chat;

import com.quitters.chat.dto.MessageResponse;
import com.quitters.chat.dto.UnreadResponse;
import java.util.List;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Live chat updates over the WebSocket (docs/decisions.md section 8.3), so nobody polls.
 * ChatService publishes an event; it is pushed only after the database commit, so a
 * message that was rolled back is never shown to anyone.
 *
 * /user/queue/messages  the new message, to both users (the sender's other tabs too)
 * /user/queue/chats     the chat's row in each user's chat list (reorder + unread badge)
 * /user/queue/unread    {total} for the navbar icon, to whoever's total changed
 */
@Component
public class ChatEvents {

    /** Published by ChatService.send. */
    public record MessageSent(MessageResponse message, long recipientId) {
    }

    /** Published by ChatService.markRead when something was actually marked read. */
    public record ChatRead(long chatId, long readerId) {
    }

    private final ChatService chatService;
    private final SimpMessagingTemplate messaging;

    public ChatEvents(ChatService chatService, SimpMessagingTemplate messaging) {
        this.chatService = chatService;
        this.messaging = messaging;
    }

    // runs after commit (the default phase), in its own read-only transaction:
    // the sending transaction is finished, so the reads below see the saved message
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onMessageSent(MessageSent event) {
        MessageResponse message = event.message();
        for (long user : List.of(message.senderId(), event.recipientId())) {
            push(user, "/queue/messages", message);
            pushChatRow(user, message.chatId());
        }
        pushUnread(event.recipientId()); // the sender's own total did not change
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onChatRead(ChatRead event) {
        // only the reader's view changed: their badge and their row in the chat list
        pushChatRow(event.readerId(), event.chatId());
        pushUnread(event.readerId());
    }

    private void pushChatRow(long user, long chatId) {
        chatService.chatRow(user, chatId).ifPresent(row -> push(user, "/queue/chats", row));
    }

    private void pushUnread(long user) {
        push(user, "/queue/unread", new UnreadResponse(chatService.unreadTotal(user)));
    }

    private void push(long user, String queue, Object payload) {
        // the user's name on the socket is their id (StompPrincipal)
        messaging.convertAndSendToUser(Long.toString(user), queue, payload);
    }
}
