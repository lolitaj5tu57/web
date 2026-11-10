package com.quitters.connection;

import com.quitters.exception.ApiException;
import com.quitters.recommendation.RecommendationRepository;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Connection requests and connections. There is at most one row per pair of users
 * (unique index on the pair), and its status is PENDING (a request) or ACCEPTED (connected).
 * Every method takes the other user's id, never the row id.
 * Anything the caller is not part of answers 404, the same as "does not exist".
 */
@Service
public class ConnectionService {

    private final ConnectionRepository connections;
    private final RecommendationRepository recommendations;
    private final TransactionTemplate transaction;

    public ConnectionService(ConnectionRepository connections,
                             RecommendationRepository recommendations,
                             TransactionTemplate transaction) {
        this.connections = connections;
        this.recommendations = recommendations;
        this.transaction = transaction;
    }

    /**
     * Me -> them. Only to someone recommended to me.
     * If they already asked me, this accepts their request (mutual request).
     * Asking again, or asking someone I am already connected to, changes nothing.
     */
    public void sendRequest(long me, long them) {
        try {
            transaction.executeWithoutResult(status -> trySendRequest(me, them));
        } catch (DataIntegrityViolationException e) {
            // A -> B and B -> A at the same moment: the unique pair index let only
            // one insert through. Run again: now we see their row and accept it.
            transaction.executeWithoutResult(status -> trySendRequest(me, them));
        }
    }

    private void trySendRequest(long me, long them) {
        Optional<ConnectionEntity> theirRequest =
                connections.findByRequesterIdAndAddresseeId(them, me);
        if (theirRequest.isPresent()) {
            theirRequest.get().setStatus(ConnectionStatus.ACCEPTED);
            return;
        }
        if (connections.findByRequesterIdAndAddresseeId(me, them).isPresent()) {
            return; // already requested (or connected): nothing to do
        }
        if (me == them || !recommendations.existsByIdUserIdAndIdRecommendedUserId(me, them)) {
            throw ApiException.notFound();
        }
        ConnectionEntity request = new ConnectionEntity();
        request.setRequesterId(me);
        request.setAddresseeId(them);
        request.setStatus(ConnectionStatus.PENDING);
        connections.saveAndFlush(request); // flush now, so a duplicate fails inside the try
    }

    /** Requests sent to me that I have not answered yet, newest first. */
    @Transactional(readOnly = true)
    public List<Long> incomingRequests(long me) {
        return connections
                .findAllByAddresseeIdAndStatusOrderByCreatedAtDesc(me, ConnectionStatus.PENDING)
                .stream()
                .map(ConnectionEntity::getRequesterId)
                .toList();
    }

    /** Accept the request they sent me. */
    @Transactional
    public void acceptRequest(long me, long them) {
        pendingRequestFrom(them, me).setStatus(ConnectionStatus.ACCEPTED);
    }

    /** Dismiss the request they sent me. They are not told, and can be recommended again. */
    @Transactional
    public void dismissRequest(long me, long them) {
        connections.delete(pendingRequestFrom(them, me));
    }

    /** Everyone I am connected to, most recent first. */
    @Transactional(readOnly = true)
    public List<Long> connectedUserIds(long me) {
        return connections.findAcceptedConnectionsForUser(me).stream()
                .map(connection -> otherUser(connection, me))
                .toList();
    }

    /** Remove the connection, whoever sent the original request. Ends the chat too. */
    @Transactional
    public void disconnect(long me, long them) {
        ConnectionEntity connection = connections.findByRequesterIdAndAddresseeId(me, them)
                .or(() -> connections.findByRequesterIdAndAddresseeId(them, me))
                .filter(found -> found.getStatus() == ConnectionStatus.ACCEPTED)
                .orElseThrow(ApiException::notFound);
        connections.delete(connection);
    }

    private ConnectionEntity pendingRequestFrom(long requester, long addressee) {
        return connections.findByRequesterIdAndAddresseeId(requester, addressee)
                .filter(found -> found.getStatus() == ConnectionStatus.PENDING)
                .orElseThrow(ApiException::notFound);
    }

    private static long otherUser(ConnectionEntity connection, long me) {
        return Objects.equals(connection.getRequesterId(), me)
                ? connection.getAddresseeId()
                : connection.getRequesterId();
    }
}
