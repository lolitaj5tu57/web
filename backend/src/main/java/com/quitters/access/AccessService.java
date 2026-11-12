package com.quitters.access;

import com.quitters.connection.ConnectionRepository;
import com.quitters.exception.ApiException;
import com.quitters.recommendation.RecommendationRepository;
import com.quitters.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Shared visibility rule for another user's profile information. */
@Service
public class AccessService {
    private final UserRepository users;
    private final RecommendationRepository recommendations;
    private final ConnectionRepository connections;

    public AccessService(UserRepository users, RecommendationRepository recommendations,
                         ConnectionRepository connections) {
        this.users = users;
        this.recommendations = recommendations;
        this.connections = connections;
    }

    @Transactional(readOnly = true)
    public void requireVisible(Long viewerId, Long targetId) {
        if (viewerId == null || targetId == null) {
            throw ApiException.notFound();
        }
        if (viewerId.equals(targetId)) {
            return;
        }
        boolean visible = users.existsById(targetId)
                && (recommendations.existsByIdUserIdAndIdRecommendedUserId(
                viewerId, targetId)
                || connections.existsVisibleConnectionBetweenUsers(
                viewerId, targetId));
        if (!visible) {
            // do not reveal whether an inaccessible user exists
            throw ApiException.notFound();
        }
    }
}
