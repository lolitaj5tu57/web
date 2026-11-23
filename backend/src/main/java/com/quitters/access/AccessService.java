package com.quitters.access;

import com.quitters.connection.ConnectionRepository;
import com.quitters.recommendation.RecommendationCheck;
import org.springframework.stereotype.Service;

/**
 * The profile visibility rule. A user may see another user only if
 * the other user is recommended to them right now, there is a pending request (either way),
 * or they are connected. Everything else answers 404, as if the user did not exist.
 * "Right now": a stored recommendation counts only while the two still match
 * (RecommendationCheck), not until the viewer happens to refresh Discover.
 */
@Service
public class AccessService {

    private final RecommendationCheck recommendationCheck;
    private final ConnectionRepository connections;

    public AccessService(RecommendationCheck recommendationCheck,
                         ConnectionRepository connections) {
        this.recommendationCheck = recommendationCheck;
        this.connections = connections;
    }

    public boolean canView(long viewerId, long targetId) {
        if (viewerId == targetId) {
            return true;
        }
        // pending or accepted, whoever sent the request
        return connections.existsVisibleConnectionBetweenUsers(viewerId, targetId)
                || recommendationCheck.stillRecommended(viewerId, targetId);
    }
}
