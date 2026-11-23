package com.quitters.chat;

import com.quitters.chat.dto.ChatSummaryResponse;
import com.quitters.chat.dto.MessagePageResponse;
import com.quitters.chat.dto.MessageResponse;
import com.quitters.connection.ConnectionService;
import com.quitters.exception.ApiException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Chats between connected users (docs/decisions.md section 8).
 * One chat per pair, stored with the smaller user id as user A.
 * Only the two users in a chat can use it, and only while they are connected:
 * anything else answers 404, the same as "does not exist". After a disconnect the
 * messages stay in the database, but the chat is hidden and closed.
 * Sending and reading publish events that ChatEvents pushes over the WebSocket.
 */
@Service
public class ChatService {

    static final int PAGE_SIZE = 30;
    static final int MAX_PAGE_SIZE = 50;

    private final ChatRepository chats;
    private final MessageRepository messages;
    private final ConnectionService connections;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;

    public ChatService(ChatRepository chats,
                       MessageRepository messages,
                       ConnectionService connections,
                       TransactionTemplate transaction,
                       ApplicationEventPublisher events) {
        this.chats = chats;
        this.messages = messages;
        this.connections = connections;
        this.transaction = transaction;
        this.events = events;
    }

    /** Start the chat with them, or resume it if it already exists. Returns the chat id. */
    public long openChat(long me, long them) {
        if (!connections.areConnected(me, them)) {
            throw ApiException.notFound();
        }
        long userA = Math.min(me, them);
        long userB = Math.max(me, them);
        try {
            return transaction.execute(status -> findOrCreate(userA, userB));
        } catch (DataIntegrityViolationException e) {
            // both users opened the chat at the same moment: the unique pair constraint
            // let only one insert through. Run again: now we find that chat.
            return transaction.execute(status -> findOrCreate(userA, userB));
        }
    }

    private long findOrCreate(long userA, long userB) {
        return chats.findByUserAIdAndUserBId(userA, userB)
                .orElseGet(() -> {
                    ChatEntity chat = new ChatEntity();
                    chat.setUserAId(userA);
                    chat.setUserBId(userB);
                    return chats.saveAndFlush(chat); // flush now, so a duplicate fails here
                })
                .getId();
    }

    /** My chats with people I am still connected to, latest message first. */
    @Transactional(readOnly = true)
    public List<ChatSummaryResponse> chatList(long me) {
        Set<Long> connected = Set.copyOf(connections.connectedUserIds(me));
        return chats.findSummariesForUser(me).stream()
                .filter(chat -> connected.contains(chat.getOtherUserId()))
                .map(chat -> new ChatSummaryResponse(chat.getChatId(), chat.getOtherUserId(),
                        chat.getLastMessageAt(), chat.getPreview(), chat.getUnreadCount()))
                .toList();
    }

    /** One chat's row from my chat list, as pushed to /user/queue/chats. */
    @Transactional(readOnly = true)
    public Optional<ChatSummaryResponse> chatRow(long me, long chatId) {
        return chatList(me).stream().filter(chat -> chat.chatId() == chatId).findFirst();
    }

    /** Unread messages over the same chats as the chat list, so closed chats never count. */
    @Transactional(readOnly = true)
    public long unreadTotal(long me) {
        return chatList(me).stream().mapToLong(ChatSummaryResponse::unreadCount).sum();
    }

    /**
     * One page of history, newest first. before = a message id from this chat:
     * returns the messages older than it. limit defaults to 30 and is capped at 50.
     */
    @Transactional(readOnly = true)
    public MessagePageResponse history(long me, long chatId, Long before, Integer limit) {
        accessibleChat(me, chatId);
        int size = limit == null ? PAGE_SIZE : Math.clamp(limit, 1, MAX_PAGE_SIZE);
        List<MessageEntity> page; // one extra row tells us if there is more
        if (before == null) {
            page = messages.findLatestMessages(chatId, size + 1);
        } else {
            MessageEntity cursor = messages.findById(before)
                    .filter(message -> message.getChatId() == chatId)
                    .orElseThrow(ApiException::notFound);
            page = messages.findOlderMessages(chatId, cursor.getCreatedAt(), cursor.getId(),
                    size + 1);
        }
        List<MessageResponse> shown = page.stream()
                .limit(size)
                .map(MessageResponse::from)
                .toList();
        return new MessagePageResponse(shown, page.size() > size);
    }

    /** Save my message. ChatEvents pushes it to both of us once this commits. */
    @Transactional
    public MessageResponse send(long me, long chatId, String content) {
        ChatEntity chat = accessibleChat(me, chatId);
        MessageEntity message = messages.saveAndFlush(newMessage(chatId, me, content));
        chat.setLastMessageAt(message.getCreatedAt()); // saved, so createdAt is set
        MessageResponse response = MessageResponse.from(message);
        events.publishEvent(new ChatEvents.MessageSent(response, otherUser(chat, me)));
        return response;
    }

    private static MessageEntity newMessage(long chatId, long senderId, String content) {
        MessageEntity message = new MessageEntity();
        message.setChatId(chatId);
        message.setSenderId(senderId);
        message.setContent(content);
        return message;
    }

    /** Mark everything the other user sent me in this chat as read. */
    @Transactional
    public void markRead(long me, long chatId) {
        accessibleChat(me, chatId);
        if (messages.markIncomingMessagesRead(chatId, me) > 0) {
            events.publishEvent(new ChatEvents.ChatRead(chatId, me)); // nothing new: no push
        }
    }

    /**
     * The other user in this chat, if I may use it right now (I'm in it and we're still
     * connected); empty otherwise. For the typing indicator, which must not answer 404s.
     */
    @Transactional(readOnly = true)
    public Optional<Long> otherParticipant(long me, long chatId) {
        return chats.findByIdForParticipant(chatId, me)
                .map(chat -> otherUser(chat, me))
                .filter(them -> connections.areConnected(me, them));
    }

    private ChatEntity accessibleChat(long me, long chatId) {
        return chats.findByIdForParticipant(chatId, me)
                .filter(chat -> connections.areConnected(me, otherUser(chat, me)))
                .orElseThrow(ApiException::notFound);
    }

    private static long otherUser(ChatEntity chat, long me) {
        return Objects.equals(chat.getUserAId(), me) ? chat.getUserBId() : chat.getUserAId();
    }
}
