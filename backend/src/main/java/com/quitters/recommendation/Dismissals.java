package com.quitters.recommendation;

import com.quitters.connection.ConnectionRepository;
import com.quitters.connection.ConnectionStatus;
import com.quitters.user.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * "We never see each other again" (docs/decisions.md section 7), in one place for every way
 * it happens: dismissing a recommendation, declining a request, and disconnecting.
 */
@Component
public class Dismissals {

    private final DismissalRepository dismissals;
    private final RecommendationRepository recommendations;
    private final ConnectionRepository connections;
    private final UserRepository users;

    public Dismissals(DismissalRepository dismissals, RecommendationRepository recommendations,
                      ConnectionRepository connections, UserRepository users) {
        this.dismissals = dismissals;
        this.recommendations = recommendations;
        this.connections = connections;
        this.users = users;
    }

    /**
     * Record that I dismissed them, and remove everything that still lets us see each other
     * (AccessService): stored recommendations both ways and a request still waiting.
     */
    @Transactional
    public void record(long me, long them) {
        // wait for a refresh or a request between us that is half done: otherwise it could
        // save what it read before this dismissal and bring them back
        users.lockPair(me, them);
        if (!dismissals.existsByIdUserIdAndIdDismissedUserId(me, them)) {
            dismissals.save(new DismissalEntity(me, them));
        }
        recommendations.deleteByIdUserIdAndIdRecommendedUserId(me, them);
        recommendations.deleteByIdUserIdAndIdRecommendedUserId(them, me);
        deletePendingRequest(them, me);
        deletePendingRequest(me, them);
    }

    /** True when either of us dismissed the other. */
    @Transactional(readOnly = true)
    public boolean between(long a, long b) {
        return dismissals.existsByIdUserIdAndIdDismissedUserId(a, b)
                || dismissals.existsByIdUserIdAndIdDismissedUserId(b, a);
    }

    private void deletePendingRequest(long requester, long addressee) {
        connections.findByRequesterIdAndAddresseeId(requester, addressee)
                .filter(row -> row.getStatus() == ConnectionStatus.PENDING)
                .ifPresent(connections::delete);
    }
}
