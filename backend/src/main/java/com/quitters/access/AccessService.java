package com.quitters.access;

import com.quitters.connection.ConnectionRepository;
import com.quitters.recommendation.RecommendationRepository;
import org.springframework.stereotype.Service;

/**
 * The profile visibility rule. A user may see another user only if
 * the other user was recommended to them, there is a pending request (either way),
 * or they are connected. Everything else answers 404, as if the user did not exist.
 */
@Service
public class AccessService {

    private final RecommendationRepository recommendations;
    private final ConnectionRepository connections;

    public AccessService(RecommendationRepository recommendations,
                         ConnectionRepository connections) {
        this.recommendations = recommendations;
        this.connections = connections;
    }

    public boolean canView(long viewerId, long targetId) {
        if (viewerId == targetId) {
            return true;
        }
        // pending or accepted, whoever sent the request
        return recommendations.existsByIdUserIdAndIdRecommendedUserId(viewerId, targetId)
                || connections.existsVisibleConnectionBetweenUsers(viewerId, targetId);
    }
}
